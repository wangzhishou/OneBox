#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""把已打好的 APK 发布到 GitCode 镜像仓库。

为什么需要这个脚本
------------------
GitCode 的仓库镜像只同步分支 / 标签 / 提交，不同步 GitHub Release 及其附件。
而国内渠道 App 的更新提醒读的是 GitCode OpenAPI（见
core/network/.../OpenSourceReleaseChecker.kt），因此国内发版必须在 GitCode 上
创建对应 release 并上传国内渠道包。

用法
----
    # 1) 在 https://gitcode.com/setting/token-classic 生成访问令牌
    export GITCODE_TOKEN=xxxxxxxx

    # 2) 发布（国内渠道包由 build_release.sh 产出到 release/）
    python3 .github/scripts/publish_gitcode_release.py --tag 1.4.0 --dir release \
        --channels xiaomi yyb oppo vivo huawei onebox --abi arm64

    # 预览将要执行的动作
    python3 .github/scripts/publish_gitcode_release.py --tag 1.4.0 --dir release --dry-run

说明
----
- 前置条件：目标 tag 必须已推送到 GitCode（脚本以 tag 作为 target_commitish）。
- 鉴权通过 HTTP 请求头 PRIVATE-TOKEN 传递，不在 URL 查询串中携带令牌。
- 幂等：同名 release 已存在时不会重建，已存在的同名附件默认跳过（加 --overwrite
  会先删同名附件再重传）。
- GitCode 侧要求仓库公开，否则客户端匿名查询 API 会返回 403。
"""

from __future__ import annotations

import argparse
import http.client
import json
import os
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

API_BASE = "https://api.gitcode.com/api/v5"
REPO = "wangzhishou/OneBox"
RELEASES_PAGE = f"https://gitcode.com/{REPO}/releases"
DOMESTIC_CHANNELS = ["xiaomi", "yyb", "oppo", "vivo", "huawei", "onebox"]
# 单文件上传（取预签名 URL + OBS PUT）的重试次数（含首次）与退避基数
PUT_ATTEMPTS = 3
PUT_RETRY_DELAY_SECONDS = 5


def request(method: str, url: str, token: str, body=None, headers=None, raw=False):
    data = None
    req_headers = {"User-Agent": "OneBox-release-script"}
    if body is not None:
        data = json.dumps(body).encode("utf-8")
        req_headers["Content-Type"] = "application/json"
    if headers:
        req_headers.update(headers)
    if token:
        req_headers["PRIVATE-TOKEN"] = token
    req = urllib.request.Request(url, data=data, headers=req_headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=120) as resp:
            payload = resp.read()
            if raw:
                return resp.status, payload
            text = payload.decode("utf-8", "replace")
            return resp.status, (json.loads(text) if text.strip() else None)
    except urllib.error.HTTPError as exc:
        detail = exc.read().decode("utf-8", "replace")
        return exc.code, {"_error": detail}
    except (urllib.error.URLError, OSError, http.client.HTTPException) as exc:
        reason = getattr(exc, "reason", exc)
        return None, {"_error": f"{type(exc).__name__}: {reason}"}


def redact(message: str, token: str) -> str:
    """兜底脱敏：防止远端异常响应意外回显令牌。"""
    return message.replace(token, "***") if token else message


def get_release(tag: str, token: str):
    url = f"{API_BASE}/repos/{REPO}/releases/tags/{urllib.parse.quote(tag, safe='')}"
    status, resp = request("GET", url, token)
    if status == 200 and isinstance(resp, dict):
        return resp
    return None


def ensure_release(tag: str, token: str, body: str, dry_run: bool) -> bool:
    url = f"{API_BASE}/repos/{REPO}/releases"
    payload = {
        "tag_name": tag,
        "name": tag,
        "body": body or f"OneBox {tag}",
        "target_commitish": tag,
        "release_status": "latest" if "-" not in tag else "pre",
    }
    if dry_run:
        print(f"[dry-run] POST {url} {json.dumps(payload, ensure_ascii=False)}")
        return True

    status, resp = request("POST", url, token, body=payload)
    if status in (200, 201):
        print(f"[ok] 已创建 GitCode release {tag}")
        return True

    # 无论接口返回何种语言错误文案，均以实际查询结果确认 release 是否已存在
    if get_release(tag, token) is not None:
        print(f"[skip] GitCode release {tag} 已存在")
        return True

    print(
        redact(
            f"[fail] 创建 GitCode release {tag} 失败 (HTTP {status}): "
            f"{json.dumps(resp, ensure_ascii=False)[:300]}",
            token,
        ),
        file=sys.stderr,
    )
    print(
        "请确认该 tag 已推送到 GitCode（git push gitcode --tags）且 GITCODE_TOKEN 具备 repo 权限。",
        file=sys.stderr,
    )
    return False


def list_attachments(tag: str, token: str) -> dict[str, object]:
    release = get_release(tag, token)
    if not release:
        return {}
    return {
        a["name"]: a.get("id")
        for a in (release.get("assets") or [])
        if isinstance(a, dict) and a.get("name")
    }


def delete_attachment(tag: str, name: str, attach_id, token: str) -> None:
    if attach_id is None:
        print(f"[warn] 未找到附件 {name} 的 attach_file_id，跳过删除")
        return
    # GitCode 删除附件需使用 attach_file_id（tag 可替代 release_id）
    tag_seg = urllib.parse.quote(tag, safe="")
    status, _ = request(
        "DELETE",
        f"{API_BASE}/repos/{REPO}/releases/{tag_seg}/attach_files/{attach_id}",
        token,
    )
    print(f"[{'ok' if status in (200, 204) else 'warn'}] 删除同名附件 {name} -> {status}")


def upload(
    tag: str,
    path: str,
    token: str,
    overwrite: bool,
    existing: dict[str, object],
    dry_run: bool,
) -> bool:
    name = os.path.basename(path)
    size = os.path.getsize(path)
    if name in existing and not overwrite:
        print(f"[skip] {name} 已存在于 GitCode ({size / 1048576:.1f}MB)")
        return True
    if name in existing and overwrite and not dry_run:
        delete_attachment(tag, name, existing.get(name), token)

    if dry_run:
        print(f"[dry-run] 上传 {name} ({size / 1048576:.1f}MB) → {RELEASES_PAGE}")
        return True

    tag_seg = urllib.parse.quote(tag, safe="")
    meta_url = (
        f"{API_BASE}/repos/{REPO}/releases/{tag_seg}/upload_url"
        f"?file_name={urllib.parse.quote(name, safe='')}"
    )

    last_error = ""
    code = 0
    for attempt in range(1, PUT_ATTEMPTS + 1):
        # 每次重试重新申请预签名地址，避免重试时签名过期；流式发送文件避免整包读入内存
        status, resp = request("GET", meta_url, token)
        if status != 200 or not isinstance(resp, dict) or not resp.get("url"):
            code = status or 0
            last_error = (
                f"取上传地址失败 HTTP {status} "
                f"{json.dumps(resp, ensure_ascii=False)[:200]}"
            )
        else:
            put_headers = {k: str(v) for k, v in (resp.get("headers") or {}).items()}
            lower_keys = {k.lower() for k in put_headers}
            if "content-type" not in lower_keys:
                put_headers["Content-Type"] = "application/octet-stream"
            if "content-length" not in lower_keys:
                put_headers["Content-Length"] = str(size)

            try:
                with open(path, "rb") as fh:
                    # 预签名地址指向华为 OBS，鉴权已包含在签名中，不可附加 GitCode 令牌
                    req = urllib.request.Request(
                        resp["url"], data=fh, headers=put_headers, method="PUT"
                    )
                    with urllib.request.urlopen(req, timeout=600) as r:
                        code = r.status
                last_error = ""
            except urllib.error.HTTPError as exc:
                code = exc.code
                detail = exc.read().decode("utf-8", "replace")[:120]
                last_error = f"PUT 失败 HTTP {code} {detail}"
            except (urllib.error.URLError, OSError, http.client.HTTPException) as exc:
                code = 0
                last_error = f"{type(exc).__name__}: {getattr(exc, 'reason', exc)}"

            if 200 <= code < 300:
                print(f"[ok] 已上传 {name} ({size / 1048576:.1f}MB)")
                return True

        if attempt < PUT_ATTEMPTS:
            delay = PUT_RETRY_DELAY_SECONDS * attempt
            print(
                redact(
                    f"[retry {attempt}/{PUT_ATTEMPTS - 1}] {name}: {last_error}; "
                    f"{delay}s 后重试",
                    token,
                )
            )
            time.sleep(delay)

    print(redact(f"[fail] {name}: {last_error or f'PUT 返回 {code}'}", token))
    return False


def collect_apks(args) -> list[str]:
    paths: list[str] = list(args.apk or [])

    dir_paths: list[str] = []
    if args.dir:
        for dirpath, dirnames, filenames in os.walk(args.dir):
            dirnames.sort()
            for fn in sorted(filenames):
                if fn.endswith(".apk"):
                    dir_paths.append(os.path.join(dirpath, fn))
        if args.channels:
            wanted = set(args.channels)
            dir_paths = [
                p for p in dir_paths if any(f"-{c}-" in os.path.basename(p) for c in wanted)
            ]
        if args.abi:
            dir_paths = [p for p in dir_paths if f"-{args.abi}-" in os.path.basename(p)]
        if args.tag:
            raw_tag = args.tag.strip()
            tag_tokens = {f"-{raw_tag}-", f"-{raw_tag.lstrip('v')}-"}
            matched = [
                p for p in dir_paths if any(tok in os.path.basename(p) for tok in tag_tokens)
            ]
            if dir_paths and not matched:
                print(
                    f"[warn] {args.dir} 下有 {len(dir_paths)} 个渠道包，但文件名均不匹配 "
                    f"tag={raw_tag}，已拒绝回退上传旧版本包",
                    file=sys.stderr,
                )
            dir_paths = matched

    paths.extend(dir_paths)
    seen, unique = set(), []
    for p in paths:
        if p not in seen:
            seen.add(p)
            unique.append(p)
    return unique


def main() -> int:
    parser = argparse.ArgumentParser(description="发布 APK 到 GitCode 镜像仓库（国内渠道更新源）")
    parser.add_argument("--tag", required=True, help="版本 tag，如 1.4.0（与 GitHub Release 一致）")
    parser.add_argument("--apk", nargs="*", help="要上传的 APK 路径（可多个，不按目录规则过滤）")
    parser.add_argument("--dir", help="从目录里递归收集匹配渠道/架构/版本号的 APK")
    parser.add_argument("--channels", nargs="*", default=DOMESTIC_CHANNELS, help="只收集这些渠道的包")
    parser.add_argument("--abi", help="只收集该架构的包，如 arm64")
    parser.add_argument("--body", default="", help="release 说明（默认用 OneBox <tag>）")
    parser.add_argument("--overwrite", action="store_true", help="覆盖 GitCode 上已有的同名附件")
    parser.add_argument("--dry-run", action="store_true", help="只打印将要执行的动作")
    args = parser.parse_args()

    token = os.environ.get("GITCODE_TOKEN", "").strip()
    if not token and not args.dry_run:
        print("缺少 GITCODE_TOKEN（在 https://gitcode.com/setting/token-classic 生成后导出）", file=sys.stderr)
        return 2

    missing = [p for p in (args.apk or []) if not os.path.isfile(p)]
    if missing:
        print(f"指定的 APK 不存在: {', '.join(missing)}", file=sys.stderr)
        return 2

    apks = collect_apks(args)
    if not apks:
        # CI 手动只打 overseas 渠道或未匹配到当前版本国内包时安静跳过
        print(
            f"没有匹配到要上传的 APK（--dir={args.dir} --channels={args.channels} "
            f"--abi={args.abi} --tag={args.tag}），跳过"
        )
        return 0

    print(f"tag={args.tag} 待上传 {len(apks)} 个包:")
    for p in apks:
        print(f"  - {os.path.basename(p)} ({os.path.getsize(p) / 1048576:.1f}MB)")

    if not ensure_release(args.tag, token, args.body, args.dry_run):
        return 1

    existing = {} if args.dry_run else list_attachments(args.tag, token)
    # 用列表推导而不是 all(generator)，避免单个附件失败短路跳过后续上传
    results = [upload(args.tag, p, token, args.overwrite, existing, args.dry_run) for p in apks]
    ok = all(results)

    print(f"\nGitCode release: {RELEASES_PAGE}")
    if not ok:
        print("有附件上传失败，可重新执行脚本补传（已成功附件会自动跳过）或到发行版编辑页手工补传。")
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
