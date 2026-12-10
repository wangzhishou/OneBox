/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */

package com.wanbaohe.document.component

import java.util.Locale

/**
 * 文档转换聚合页底部 Tab。
 */
enum class DocumentConvertTab {
    /** 云端 OCR：PDF / 图片 → Markdown 文本 */
    TO_TEXT,

    /** 云端版面还原：PDF / 图片 → Word / Excel */
    TO_WORD,

    /** 本机离线批量：Word / ODT / RTF / MD → PDF */
    TO_PDF;

    companion object {
        fun fromIndex(index: Int): DocumentConvertTab =
            entries.getOrNull(index) ?: TO_TEXT

        fun fromKey(key: String?): DocumentConvertTab = when (key?.trim()?.lowercase(Locale.ROOT)) {
            "word", "docx", "doc", "excel", "to_word" -> TO_WORD
            "pdf", "local_pdf", "word_to_pdf", "to_pdf" -> TO_PDF
            else -> TO_TEXT
        }
    }
}
