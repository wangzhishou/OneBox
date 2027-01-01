"""Regenerate the offline index with Python 3 and `uv run --with holidays==0.111`.
Source: https://github.com/vacanza/holidays (MIT, license bundled with the index).
No network, Python or date rule interpreter is needed at runtime.
"""
from datetime import date as civil_date, timedelta
from pathlib import Path
import re
import holidays

ROOT = Path(__file__).resolve().parents[1] / "src/main/assets/calendar"
YEARS = range(2001, 2036)
REGIONS = (
    "CN HK TW SG JP KR IN TH VN ID PH "
    "US CA GB AU DE FR ES IT PL RU UA TR EG BR MX"
).split()
LANGUAGES = (
    "en_US zh_CN zh_TW zh_HK ja ko hi de fr es it_IT pt_BR ru ar_EG ar th vi id fil tr pl uk"
).split()

# Supplemental Simplified Chinese names for regions without upstream zh_CN.
ZH = {
    # Common / Christian / International
    "New Year's Day": "元旦",
    "New Year's Eve": "跨年夜",
    "Christmas Day": "圣诞节",
    "Christmas": "圣诞节",
    "Christmas Eve": "平安夜",
    "Second Day of Christmas": "圣诞节次日",
    "Boxing Day": "节礼日",
    "Good Friday": "耶稣受难日",
    "Maundy Thursday": "濯足节",
    "Black Saturday": "圣周六",
    "Easter Sunday": "复活节",
    "Easter Sunday (Pascha)": "复活节",
    "Easter Monday": "复活节星期一",
    "Ascension Day": "耶稣升天节",
    "Pentecost": "五旬节",
    "Pentecost Monday": "圣灵降临节星期一",
    "Corpus Christi": "圣体节",
    "Epiphany": "主显节",
    "Assumption Day": "圣母升天节",
    "Assumption Of Mary Day": "圣母升天节",
    "Immaculate Conception": "圣母无染原罪节",
    "All Saints' Day": "诸圣节",
    "All Saints' Eve": "万圣夜",
    "All Souls' Day": "追思已亡节",
    "Halloween": "万圣夜",
    "Valentine's Day": "情人节",
    "Mother's Day": "母亲节",
    "Father's Day": "父亲节",
    "Labor Day": "劳动节",
    "International Labor Day": "国际劳动节",
    "Worker's Day": "劳动节",
    "National Labor Day": "全国劳动节",
    "International Women's Day": "国际妇女节",
    "International Workers' Solidarity Day": "国际劳动节",
    "Labor and Solidarity Day": "劳动与团结日",
    "Independence Day": "独立日",
    "National Day": "国庆节",
    "Republic Day": "共和国日",
    "Constitution Day": "宪法日",
    "Liberation Day": "解放日",
    "Victory Day": "胜利日",
    "Memorial Day": "阵亡将士纪念日",
    "Children's Day": "儿童节",
    "National Children's Day": "儿童节",
    "Armed Forces Day": "建军节",
    "Day off": "调休",
    "Substitute Holiday": "补休",
    "Temporary Public Holiday": "临时公休日",
    "Bridge Public Holiday": "连休公休日",
    "Election Day": "选举日",
    "General Election Day": "大选日",
    "Presidential Election Day": "总统选举日",
    "Local Election Day": "地方选举日",
    "Legislative Election Day": "议会选举日",
    "National Assembly Election Day": "国会选举日",
    "Thai Election Day": "泰国大选日",
    "Lunar New Year": "农历新年",
    "Chinese New Year": "春节",
    "Lunar New Year's Eve": "农历除夕",
    # Islamic
    "Eid al-Fitr": "开斋节",
    "Eid al-Fitr Second Day": "开斋节次日",
    "Eid al-Adha": "古尔邦节",
    "Day of Arafah": "阿拉法特日",
    "Islamic New Year": "伊斯兰新年",
    "Prophet's Birthday": "圣纪节",
    "Isra' and Mi'raj": "夜行登霄节",
    "Ashura": "阿舒拉节",
    # Japan
    "Coming of Age Day": "成人节",
    "Foundation Day": "建国纪念日",
    "Emperor's Birthday": "天皇诞辰",
    "Emperor's Enthronement Day": "天皇即位日",
    "Vernal Equinox Day": "春分日",
    "Showa Day": "昭和日",
    "Greenery Day": "绿之日",
    "Marine Day": "海之日",
    "Mountain Day": "山之日",
    "Respect for the Aged Day": "敬老日",
    "Autumnal Equinox Day": "秋分日",
    "Sports Day": "体育日",
    "Physical Education Day": "体育日",
    "Culture Day": "文化日",
    "Labor Thanksgiving Day": "勤劳感谢日",
    "National Holiday": "国民休日",
    # Korea
    "Korean New Year": "韩国春节",
    "The day preceding Korean New Year": "韩国除夕",
    "The second day of Korean New Year": "韩国春节次日",
    "Chuseok": "秋夕",
    "The day preceding Chuseok": "秋夕前夜",
    "The second day of Chuseok": "秋夕次日",
    "Independence Movement Day": "三一节",
    "Tree Planting Day": "植木日",
    "Buddha's Birthday": "佛诞日",
    "National Foundation Day": "开天节",
    "Hangul Day": "韩文日",
    "2002 FIFA World Cup National Team Semi-Finals Celebrations": "2002世界杯四强纪念日",
    # India
    "Maha Shivaratri": "湿婆节",
    "Holi": "洒红节",
    "Ram Navami": "罗摩诞辰",
    "Mahavira's Birthday": "大雄诞辰",
    "Dr. B. R. Ambedkar's Birthday": "安贝德卡尔诞辰",
    "Buddha Purnima": "佛诞节",
    "Janmashtami (Vaishnava)": "奎师那诞辰",
    "Mahatma Gandhi's Birthday": "甘地诞辰",
    "Dussehra": "十胜节",
    "Dussehra (Mahanavami)": "十胜节（大九日）",
    "Diwali": "排灯节",
    "Guru Nanak's Birthday": "那纳克诞辰",
    # Thailand
    "Makha Bucha": "万佛节",
    "Visakha Bucha": "卫塞节",
    "Asarnha Bucha": "三宝佛节",
    "Buddhist Lent Day": "守夏节",
    "Songkran Festival": "宋干节",
    "Chakri Memorial Day": "节基王朝纪念日",
    "Coronation Day": "加冕日",
    "HM King Bhumibol Adulyadej's Birthday": "拉玛九世诞辰",
    "HM King Bhumibol Adulyadej the Great's Birthday": "拉玛九世诞辰",
    "HM King Bhumibol Adulyadej Memorial Day": "拉玛九世逝世纪念日",
    "HM King Bhumibol Adulyadej the Great Memorial Day": "拉玛九世逝世纪念日",
    "HM King Chulalongkorn Memorial Day": "五世王纪念日",
    "HM King Maha Vajiralongkorn's Birthday": "拉玛十世诞辰",
    "HM Queen Suthida's Birthday": "素提达王后诞辰",
    "HM Queen Sirikit's Birthday": "诗丽吉王太后诞辰",
    "HM Queen Sirikit The Queen Mother's Birthday": "诗丽吉王太后诞辰",
    "HM Queen Sirikit The Queen Mother's Birthday Anniversary": "诗丽吉王太后诞辰",
    "National Father's Day": "泰国父亲节",
    "National Mother's Day": "泰国母亲节",
    "Day of Mourning for HM King Bhumibol Adulyadej": "拉玛九世哀悼日",
    "HM King Bhumibol Adulyadej's 60th Anniversary of Accession Event": "拉玛九世登基60周年",
    "HM King Bhumibol Adulyadej's Royal Cremation Ceremony": "拉玛九世皇家火葬日",
    "HM King Maha Vajiralongkorn's Coronation Celebrations": "拉玛十世加冕庆典",
    "HM Queen Sirikit The Queen Mother's Royal Cremation Ceremony": "诗丽吉王太后皇家火葬日",
    "Emergency Lockdown (2011 Thailand Floods)": "紧急停工（2011洪灾）",
    "Emergency Lockdown (Thai Military Coup d'état)": "紧急停工日",
    "Emergency Lockdown (Thai Political Unrest)": "紧急停工日",
    # Vietnam
    "29 of Lunar New Year": "腊月二十九",
    "Second Day of Lunar New Year": "春节初二",
    "Third Day of Lunar New Year": "春节初三",
    "Fourth Day of Lunar New Year": "春节初四",
    "Fifth Day of Lunar New Year": "春节初五",
    "Sixth Day of Lunar New Year": "春节初六",
    "Hung Kings' Commemoration Day": "雄王节",
    "Liberation Day/Reunification Day": "南方解放日",
    "Vietnam Cultural Day": "越南文化日",
    # Indonesia
    "Day of Silence": "静居日",
    "Pancasila Day": "建国五项原则日",
    "Vesak Day": "卫塞节",
    # Philippines
    "Day of Valor": "勇士日",
    "EDSA People Power Revolution Anniversary": "人民力量革命纪念日",
    "Ninoy Aquino Day": "阿基诺纪念日",
    "National Heroes Day": "国家英雄日",
    "Bonifacio Day": "博尼法西奥日",
    "Rizal Day": "黎刹日",
    "Additional special (non-working) day": "特别非工作日",
    "Elections special (non-working) day": "选举特别非工作日",
    # US / CA / GB / AU
    "Martin Luther King Jr. Day": "马丁·路德·金纪念日",
    "Groundhog Day": "土拨鼠日",
    "Washington's Birthday": "华盛顿诞辰",
    "Saint Patrick's Day": "圣帕特里克节",
    "Columbus Day": "哥伦布日",
    "Thanksgiving Day": "感恩节",
    "Veterans Day": "退伍军人节",
    "Juneteenth National Independence Day": "六月节",
    "Family Day": "家庭日",
    "Victoria Day": "维多利亚日",
    "Canada Day": "加拿大日",
    "May Day": "五一银行假日",
    "Spring Bank Holiday": "春季银行假日",
    "Late Summer Bank Holiday": "夏末银行假日",
    "Golden Jubilee of Elizabeth II": "伊丽莎白二世登基50周年",
    "Diamond Jubilee of Elizabeth II": "伊丽莎白二世登基60周年",
    "Platinum Jubilee of Elizabeth II": "伊丽莎白二世登基70周年",
    "Wedding of William and Catherine": "王室婚礼纪念日",
    "State Funeral of Queen Elizabeth II": "伊丽莎白二世国葬日",
    "Coronation of Charles III": "查尔斯三世加冕日",
    "Australia Day": "澳大利亚日",
    "ANZAC Day": "澳新军团日",
    "National Day of Mourning for Queen Elizabeth II": "伊丽莎白二世全国哀悼日",
    # Europe (DE / FR / ES / IT / PL / UA / TR)
    "German Unity Day": "德国统一日",
    "Reformation Day": "宗教改革日",
    "Armistice Day": "停战纪念日",
    "National Unity Day": "国家统一日",
    "Anniversary of the Unification of Italy": "意大利统一纪念日",
    "Saint Stephen's Day": "圣斯蒂芬节",
    "Saint Francis of Assisi, Patron Saint of Italy": "圣方济各节",
    "National Day of the Third of May": "五月三日宪法日",
    "National Independence Day": "国家独立日",
    "National Independence Day - 100th anniversary": "波兰独立百年纪念日",
    "Day of the Constitution of Ukraine": "乌克兰宪法日",
    "Defender of Ukraine Day": "乌克兰保卫者日",
    "Day of defenders of Ukraine": "乌克兰保卫者日",
    "Ukrainian Statehood Day": "乌克兰建国日",
    "Day of Victory over Nazism in World War II (Victory Day)": "二战胜利日",
    "Day of Remembrance and Victory over Nazism in World War II 1939-1945": "二战纪念与胜利日",
    "National Sovereignty and Children's Day": "国家主权及儿童节",
    "Commemoration of Atatürk, Youth and Sports Day": "青年与体育节",
    "Democracy and National Unity Day": "民主与国家团结日",
    # Egypt
    "Coptic Christmas Day": "科普特圣诞节",
    "Spring Festival": "闻风节",
    "Sinai Liberation Day": "西奈解放日",
    "July 23 Revolution Day": "七月革命日",
    "June 30 Revolution Day": "六三〇革命日",
    "Police Day": "警察日",
    "January 25th Revolution and National Police Day": "革命与警察日",
    # Brazil / Mexico
    "Universal Fraternization Day": "元旦",
    "Tiradentes' Day": "蒂拉登特斯日",
    "Our Lady of Aparecida": "圣母阿帕雷西达节",
    "Republic Proclamation Day": "共和国宣告日",
    "National Day of Zumbi and Black Awareness": "黑人意识日",
    "Benito Juárez's birthday": "华雷斯诞辰",
    "Revolution Day": "墨西哥革命日",
    "Change of Federal Government": "联邦政府交接日",
}

# Character-level Simplified -> Traditional table covering all characters used in ZH.
S2T = str.maketrans({
    "万": "萬", "东": "東", "丧": "喪", "义": "義", "乌": "烏", "乐": "樂", "乔": "喬",
    "乱": "亂", "亚": "亞", "产": "產", "亲": "親", "仅": "僅", "仪": "儀", "们": "們",
    "伟": "偉", "传": "傳", "伦": "倫", "体": "體", "余": "餘", "侠": "俠", "保": "保",
    "党": "黨", "兰": "蘭", "兴": "興", "军": "軍", "农": "農", "冲": "沖", "决": "決",
    "净": "淨", "准": "準", "凉": "涼", "减": "減", "几": "幾", "凯": "凱", "击": "擊",
    "划": "劃", "刘": "劉", "则": "則", "创": "創", "别": "別", "制": "製", "剑": "劍",
    "剧": "劇", "劝": "勸", "办": "辦", "务": "務", "动": "動", "励": "勵", "劳": "勞",
    "势": "勢", "勋": "勳", "匀": "勻", "区": "區", "医": "醫", "华": "華", "协": "協",
    "单": "單", "卖": "賣", "卫": "衛", "历": "曆", "厉": "厲", "压": "壓", "厌": "厭",
    "厦": "廈", "发": "發", "变": "變", "叙": "敘", "叶": "葉", "号": "號", "叹": "歎",
    "听": "聽", "启": "啟", "吴": "吳", "员": "員", "咏": "詠", "响": "響", "团": "團",
    "园": "園", "围": "圍", "国": "國", "图": "圖", "圣": "聖", "场": "場", "坏": "壞",
    "块": "塊", "坚": "堅", "坛": "壇", "坝": "壩", "坠": "墜", "执": "執", "培": "培",
    "报": "報", "壮": "壯", "声": "聲", "壳": "殼", "壶": "壺", "备": "備", "复": "復",
    "够": "夠", "头": "頭", "夸": "誇", "夹": "夾", "夺": "奪", "奖": "獎", "奥": "奧",
    "妈": "媽", "妇": "婦", "妆": "妝", "孙": "孫", "学": "學", "宁": "寧", "宝": "寶",
    "实": "實", "审": "審", "宪": "憲", "宫": "宮", "宽": "寬", "宾": "賓", "对": "對",
    "寻": "尋", "导": "導", "寿": "壽", "将": "將", "尔": "爾", "尘": "塵", "尧": "堯",
    "尽": "盡", "层": "層", "届": "屆", "属": "屬", "岁": "歲", "岗": "崗", "岛": "島",
    "岭": "嶺", "岳": "嶽", "币": "幣", "帅": "帥", "师": "師", "帐": "帳", "带": "帶",
    "帧": "幀", "帮": "幫", "广": "廣", "庄": "莊", "庆": "慶", "庐": "廬", "库": "庫",
    "应": "應", "庙": "廟", "庞": "龐", "废": "廢", "开": "開", "异": "異", "弃": "棄",
    "张": "張", "弥": "彌", "弯": "彎", "弹": "彈", "强": "強", "归": "歸", "当": "當",
    "录": "錄", "彦": "彥", "彻": "徹", "征": "徵", "径": "徑", "忆": "憶", "忧": "憂",
    "怀": "懷", "态": "態", "总": "總", "恳": "懇", "恶": "惡", "恼": "惱", "悬": "懸",
    "惊": "驚", "惧": "懼", "惨": "慘", "惩": "懲", "惫": "憊", "战": "戰", "戏": "戲",
    "户": "戶", "扎": "紮", "扑": "撲", "托": "託", "执": "執", "扩": "擴", "扫": "掃",
    "扬": "揚", "扰": "擾", "抚": "撫", "抛": "拋", "报": "報", "拟": "擬", "拥": "擁",
    "拨": "撥", "择": "擇", "挂": "掛", "挚": "摯", "挤": "擠", "挥": "揮", "损": "損",
    "换": "換", "据": "據", "捷": "捷", "掌": "掌", "掷": "擲", "掸": "撣", "摇": "搖",
    "摊": "攤", "摄": "攝", "摆": "擺", "携": "攜", "攒": "攢", "敌": "敵", "数": "數",
    "斋": "齋", "断": "斷", "无": "無", "旧": "舊", "时": "時", "旷": "曠", "昼": "晝",
    "显": "顯", "晋": "晉", "晒": "曬", "晓": "曉", "晕": "暈", "暂": "暫", "术": "術",
    "机": "機", "杀": "殺", "杂": "雜", "权": "權", "条": "條", "来": "來", "杨": "楊",
    "杰": "傑", "极": "極", "构": "構", "枣": "棗", "枪": "槍", "枫": "楓", "柜": "櫃",
    "标": "標", "栈": "棧", "栋": "棟", "栏": "欄", "树": "樹", "样": "樣", "桩": "樁",
    "梦": "夢", "检": "檢", "椭": "橢", "楼": "樓", "概": "概", "欢": "歡", "欧": "歐",
    "歼": "殲", "残": "殘", "殡": "殯", "毁": "毀", "毕": "畢", "毡": "氈", "气": "氣",
    "氢": "氫", "氧": "氧", "汇": "匯", "汉": "漢", "汤": "湯", "汹": "洶", "汽": "汽",
    "沟": "溝", "没": "沒", "沧": "滄", "沪": "滬", "泼": "潑", "洁": "潔", "洒": "灑",
    "洼": "窪", "浇": "澆", "浊": "濁", "测": "測", "济": "濟", "浑": "渾", "浓": "濃",
    "浙": "浙", "涛": "濤", "涝": "澇", "润": "潤", "涨": "漲", "涩": "澀", "淀": "澱",
    "渊": "淵", "渐": "漸", "渔": "漁", "渗": "滲", "温": "溫", "湾": "灣", "湿": "濕",
    "溃": "潰", "溅": "濺", "满": "滿", "滤": "濾", "滥": "濫", "滨": "濱", "滩": "灘",
    "灭": "滅", "灯": "燈", "灵": "靈", "灾": "災", "灿": "燦", "炉": "爐", "点": "點",
    "炼": "煉", "炽": "熾", "烂": "爛", "烃": "烴", "烈": "烈", "烛": "燭", "烟": "煙",
    "烦": "煩", "烧": "燒", "烫": "燙", "热": "熱", "焕": "煥", "爷": "爺", "尔": "爾",
    "墙": "牆", "牍": "牘", "牵": "牽", "牺": "犧", "状": "狀", "犹": "猶", "独": "獨",
    "狭": "狹", "狮": "獅", "狱": "獄", "猎": "獵", "猪": "豬", "献": "獻", "玛": "瑪",
    "环": "環", "现": "現", "玲": "玲", "玺": "璽", "珊": "珊", "琐": "瑣", "琼": "瓊",
    "瑶": "瑤", "瓮": "甕", "电": "電", "画": "畫", "畅": "暢", "畴": "疇", "疗": "療",
    "疟": "瘧", "疯": "瘋", "疮": "瘡", "症": "症", "痒": "癢", "痛": "痛", "痴": "癡",
    "瘪": "癟", "瘫": "癱", "发": "發", "皑": "皚", "皱": "皺", "监": "監", "盖": "蓋",
    "盗": "盜", "盘": "盤", "盛": "盛", "目": "目", "盲": "盲", "瞩": "矚", "矫": "矯",
    "矿": "礦", "码": "碼", "砂": "砂", "砖": "磚", "砚": "硯", "硕": "碩", "确": "確",
    "碱": "鹼", "碍": "礙", "礼": "禮", "祯": "禎", "祷": "禱", "祸": "禍", "禀": "稟",
    "离": "離", "秃": "禿", "种": "種", "积": "積", "称": "稱", "移": "移", "秽": "穢",
    "税": "稅", "稳": "穩", "穷": "窮", "窃": "竊", "窍": "竅", "窑": "窯", "窜": "竄",
    "窝": "窩", "窥": "窺", "竞": "競", "笔": "筆", "笋": "筍", "筑": "築", "筛": "篩",
    "筹": "籌", "签": "簽", "简": "簡", "算": "算", "箱": "箱", "篇": "篇", "篮": "籃",
    "篱": "籬", "类": "類", "粮": "糧", "粹": "粹", "精": "精", "系": "系", "紧": "緊",
    "纠": "糾", "红": "紅", "纤": "纖", "约": "約", "级": "級", "纪": "紀", "纬": "緯",
    "纯": "純", "纳": "納", "纵": "縱", "纷": "紛", "纸": "紙", "纹": "紋", "纺": "紡",
    "纽": "紐", "线": "線", "练": "練", "组": "組", "绅": "紳", "细": "細", "织": "織",
    "终": "終", "绊": "絆", "绍": "紹", "经": "經", "绑": "綁", "绒": "絨", "结": "結",
    "绕": "繞", "绘": "繪", "给": "給", "绚": "絢", "络": "絡", "绝": "絕", "绞": "絞",
    "统": "統", "继": "繼", "绩": "績", "绪": "緒", "续": "續", "绰": "綽", "绳": "繩",
    "维": "維", "绵": "綿", "综": "綜", "绿": "綠", "缀": "綴", "缅": "緬", "缆": "纜",
    "缉": "緝", "缎": "緞", "缓": "緩", "缔": "締", "缕": "縷", "编": "編", "缘": "緣",
    "缝": "縫", "缩": "縮", "缴": "繳", "缸": "缸", "网": "網", "罗": "羅", "罚": "罰",
    "罢": "罷", "翘": "翹", "圣": "聖", "闻": "聞", "联": "聯", "聪": "聰", "肃": "肅",
    "肠": "腸", "肤": "膚", "肿": "腫", "胀": "脹", "胁": "脅", "胆": "膽", "胜": "勝",
    "脉": "脈", "胫": "脛", "脱": "脫", "腊": "臘", "腐": "腐", "腻": "膩", "腾": "騰",
    "舆": "輿", "舍": "舍", "舰": "艦", "舱": "艙", "艰": "艱", "艳": "豔", "艺": "藝",
    "节": "節", "芦": "蘆", "花": "花", "苍": "蒼", "苏": "蘇", "苑": "苑", "苹": "蘋",
    "范": "範", "茎": "莖", "茧": "繭", "荆": "荊", "荐": "薦", "草": "草", "荣": "榮",
    "药": "藥", "莱": "萊", "莲": "蓮", "获": "獲", "莹": "瑩", "营": "營", "萧": "蕭",
    "萨": "薩", "落": "落", "著": "著", "葛": "葛", "蒋": "蔣", "蒙": "蒙", "蓝": "藍",
    "蕴": "蘊", "虏": "虜", "虑": "慮", "虚": "虛", "虫": "蟲", "虽": "雖", "虾": "蝦",
    "蚀": "蝕", "蚁": "蟻", "蚕": "蠶", "蛮": "蠻", "蛰": "蟄", "融": "融", "卫": "衛",
    "补": "補", "表": "表", "衬": "襯", "衰": "衰", "装": "裝", "裤": "褲", "西": "西",
    "要": "要", "覆": "覆", "见": "見", "观": "觀", "规": "規", "觅": "覓", "视": "視",
    "览": "覽", "觉": "覺", "触": "觸", "誉": "譽", "计": "計", "订": "訂", "认": "認",
    "讨": "討", "让": "讓", "训": "訓", "议": "議", "讯": "訊", "记": "記", "讲": "講",
    "讳": "諱", "许": "許", "论": "論", "设": "設", "访": "訪", "证": "證", "评": "評",
    "识": "識", "诉": "訴", "诊": "診", "词": "詞", "译": "譯", "试": "試", "诗": "詩",
    "诚": "誠", "话": "話", "诞": "誕", "询": "詢", "该": "該", "详": "詳", "语": "語",
    "误": "誤", "说": "說", "请": "請", "诸": "諸", "诺": "諾", "读": "讀", "课": "課",
    "谁": "誰", "调": "調", "谅": "諒", "谈": "談", "谋": "謀", "谓": "謂", "谜": "謎",
    "谢": "謝", "谨": "謹", "谱": "譜", "谷": "谷", "贝": "貝", "贞": "貞", "负": "負",
    "贡": "貢", "财": "財", "责": "責", "贤": "賢", "败": "敗", "货": "貨", "质": "質",
    "贩": "販", "贪": "貪", "贫": "貧", "购": "購", "贮": "貯", "贯": "貫", "贱": "賤",
    "贴": "貼", "贵": "貴", "贷": "貸", "贸": "貿", "费": "費", "贺": "賀", "贼": "賊",
    "贾": "賈", "贿": "賄", "资": "資", "赏": "賞", "赐": "賜", "赔": "賠", "赖": "賴",
    "赛": "賽", "赞": "贊", "赠": "贈", "赢": "贏", "赶": "趕", "赵": "趙", "趋": "趨",
    "跃": "躍", "践": "踐", "踊": "踴", "踪": "蹤", "躯": "軀", "车": "車", "轨": "軌",
    "轩": "軒", "转": "轉", "轮": "輪", "软": "軟", "轰": "轟", "轻": "輕", "载": "載",
    "轿": "轎", "较": "較", "辅": "輔", "辆": "輛", "辈": "輩", "辉": "輝", "辑": "輯",
    "输": "輸", "辖": "轄", "辞": "辭", "辩": "辯", "边": "邊", "辽": "遼", "达": "達",
    "迁": "遷", "过": "過", "迈": "邁", "运": "運", "还": "還", "这": "這", "进": "進",
    "远": "遠", "违": "違", "连": "連", "迟": "遲", "迹": "跡", "适": "適", "选": "選",
    "逊": "遜", "递": "遞", "逻": "邏", "遗": "遺", "遥": "遙", "邓": "鄧", "郑": "鄭",
    "邻": "鄰", "郁": "鬱", "酿": "釀", "释": "釋", "里": "里", "鉴": "鑑", "针": "針",
    "钉": "釘", "钓": "釣", "钙": "鈣", "钝": "鈍", "钞": "鈔", "钟": "鐘", "钠": "鈉",
    "钢": "鋼", "钦": "欽", "钧": "鈞", "铃": "鈴", "铁": "鐵", "铂": "鉑", "铅": "鉛",
    "铆": "鉚", "铜": "銅", "铝": "鋁", "铭": "銘", "铬": "鉻", "银": "銀", "铸": "鑄",
    "铺": "鋪", "链": "鏈", "销": "銷", "锁": "鎖", "锅": "鍋", "锋": "鋒", "错": "錯",
    "锦": "錦", "锡": "錫", "键": "鍵", "镇": "鎮", "镜": "鏡", "长": "長", "门": "門",
    "闪": "閃", "闭": "閉", "问": "問", "闯": "闖", "闰": "閏", "闲": "閒", "间": "間",
    "闷": "悶", "闸": "閘", "闹": "鬧", "闻": "聞", "阀": "閥", "阁": "閣", "阅": "閱",
    "阉": "閹", "队": "隊", "阳": "陽", "阴": "陰", "阵": "陣", "阶": "階", "际": "際",
    "陆": "陸", "陈": "陳", "陕": "陝", "险": "險", "随": "隨", "隐": "隱", "隶": "隸",
    "难": "難", "雏": "雛", "雕": "雕", "雾": "霧", "静": "靜", "韦": "韋", "韧": "韌",
    "韩": "韓", "韵": "韻", "页": "頁", "顶": "頂", "顷": "頃", "项": "項", "顺": "順",
    "须": "須", "顽": "頑", "顾": "顧", "顿": "頓", "颁": "頒", "颂": "頌", "预": "預",
    "领": "領", "颇": "頗", "颈": "頸", "频": "頻", "颗": "顆", "题": "題", "颜": "顏",
    "额": "額", "颠": "顛", "风": "風", "飘": "飄", "飞": "飛", "饥": "饑", "饭": "飯",
    "饮": "飲", "饰": "飾", "饱": "飽", "饲": "飼", "饼": "餅", "馆": "館", "首": "首",
    "马": "馬", "驳": "駁", "驻": "駐", "驾": "駕", "驶": "駛", "骄": "驕", "验": "驗",
    "骑": "騎", "骗": "騙", "骚": "騷", "骤": "驟", "骨": "骨", "脏": "臟", "体": "體",
    "发": "發", "闹": "鬧", "郁": "鬱", "鱼": "魚", "鲁": "魯", "鲜": "鮮", "鸟": "鳥",
    "鸣": "鳴", "鸭": "鴨", "鸿": "鴻", "鹅": "鵝", "鹰": "鷹", "麦": "麥", "麻": "麻",
    "黄": "黃", "黎": "黎", "齐": "齊", "齿": "齒", "龄": "齡", "龙": "龍", "龟": "龜",
    "儿": "兒", "腊": "臘", "丽": "麗", "贝": "貝", "尔": "爾", "产": "產", "兰": "蘭",
    "净": "淨", "圣": "聖", "坛": "壇", "复": "復", "宪": "憲", "寻": "尋", "岁": "歲",
    "庆": "慶", "开": "開", "战": "戰", "扫": "掃", "斋": "齋", "无": "無", "显": "顯",
    "树": "樹", "欢": "歡", "泼": "潑", "洒": "灑", "满": "滿", "灯": "燈", "灵": "靈",
    "礼": "禮", "种": "種", "节": "節", "荣": "榮", "萨": "薩", "补": "補", "观": "觀",
    "诞": "誕", "调": "調", "贤": "賢", "赠": "贈", "跃": "躍", "车": "車", "进": "進",
    "远": "遠", "连": "連", "选": "選", "释": "釋", "钟": "鐘", "门": "門", "间": "間",
    "队": "隊", "阳": "陽", "阵": "陣", "陆": "陸", "险": "險", "韩": "韓", "领": "領",
    "风": "風", "飞": "飛", "马": "馬", "鲜": "鮮", "龙": "龍", "齐": "齊", "团": "團",
    "国": "國", "图": "圖", "场": "場", "声": "聲", "头": "頭", "实": "實", "对": "對",
    "将": "將", "师": "師", "带": "帶", "广": "廣", "应": "應", "总": "總", "报": "報",
    "换": "換", "时": "時", "机": "機", "权": "權", "条": "條", "来": "來", "极": "極",
    "标": "標", "样": "樣", "残": "殘", "气": "氣", "汉": "漢", "济": "濟", "温": "溫",
    "湾": "灣", "湿": "濕", "热": "熱", "独": "獨", "现": "現", "电": "電", "画": "畫",
    "矿": "礦", "确": "確", "离": "離", "积": "積", "称": "稱", "稳": "穩", "竞": "競",
    "笔": "筆", "签": "簽", "简": "簡", "类": "類", "纪": "紀", "组": "組", "织": "織",
    "终": "終", "经": "經", "结": "結", "统": "統", "继": "繼", "续": "續", "维": "維",
    "绿": "綠", "编": "編", "罗": "羅", "联": "聯", "胜": "勝", "苏": "蘇", "营": "營",
    "蓝": "藍", "虑": "慮", "虽": "雖", "装": "裝", "见": "見", "规": "規", "视": "視",
    "觉": "覺", "计": "計", "认": "認", "议": "議", "记": "記", "讲": "講", "许": "許",
    "论": "論", "设": "設", "访": "訪", "证": "證", "评": "評", "识": "識", "词": "詞",
    "译": "譯", "试": "試", "诚": "誠", "话": "話", "该": "該", "详": "詳", "语": "語",
    "说": "說", "请": "請", "诸": "諸", "读": "讀", "谈": "談", "谢": "謝", "负": "負",
    "财": "財", "责": "責", "质": "質", "购": "購", "贵": "貴", "贸": "貿", "费": "費",
    "贺": "賀", "资": "資", "赏": "賞", "赛": "賽", "赞": "贊", "转": "轉", "轮": "輪",
    "轻": "輕", "较": "較", "输": "輸", "边": "邊", "达": "達", "过": "過", "运": "運",
    "还": "還", "这": "這", "适": "適", "遗": "遺", "铁": "鐵", "银": "銀", "长": "長",
    "问": "問", "阅": "閱", "际": "際", "随": "隨", "难": "難", "顺": "順", "须": "須",
    "顾": "顧", "预": "預", "题": "題", "颜": "顏", "饭": "飯", "饮": "飲", "馆": "館",
    "验": "驗", "黄": "黃", "龄": "齡",
})


# Published rest periods include weekends omitted by public-holiday-only calendars.
# https://www.beijing.gov.cn/zhengce/zhengcefagui/202511/t20251104_4258873.html
# https://chinajob.mohrss.gov.cn/h5/c/2026-11-09/635850.shtml
# Each tuple gives month, first and last rest day, and the festival date used for its label.
CN_BREAKS = {
    2026: [(1, 1, 3, 1), (2, 15, 23, 17), (4, 4, 6, 5), (5, 1, 5, 1),
           (6, 19, 21, 19), (9, 25, 27, 25), (10, 1, 7, 1)],
    2027: [(1, 1, 3, 1), (2, 5, 13, 6), (4, 3, 5, 5), (5, 1, 5, 1),
           (6, 9, 9, 9), (9, 15, 15, 15), (10, 1, 7, 1)],
}

SUBSTITUTED_RE = re.compile(r"^Day off \(substituted from [^)]+\)$")
SUFFIX_RE = re.compile(r"\s*\((observed|in lieu|estimated|observed, estimated)\)$")


def is_substituted(en_name: str) -> bool:
    return bool(SUBSTITUTED_RE.match(en_name))


def is_observed_or_substitute(en_name: str) -> bool:
    if is_substituted(en_name):
        return True
    parts = [p.strip() for p in en_name.split("; ")]
    return all(
        p.startswith("Alternative holiday for ")
        or p in {"Substitute Holiday", "Bridge Public Holiday", "Temporary Public Holiday"}
        or p.endswith("(observed)")
        or p.endswith("(in lieu)")
        or p.endswith("(observed, estimated)")
        for p in parts
    )


def translate_zh_part(part: str) -> str:
    p = part.strip()
    is_alt = False
    if p.startswith("Alternative holiday for "):
        p = p.removeprefix("Alternative holiday for ").strip()
        is_alt = True
    m = SUFFIX_RE.search(p)
    suffix = ""
    if m:
        tag = m.group(1)
        p = p[:m.start()].strip()
        if "observed" in tag or "in lieu" in tag:
            is_alt = True
    if is_substituted(part):
        return "调休"
    translated = ZH.get(p, "")
    if not translated:
        return ""
    if is_alt:
        suffix = "（补休）"
    return translated + suffix


def translate_zh(en_name: str) -> str:
    parts = [translate_zh_part(p) for p in en_name.split("; ")]
    if not all(parts):
        return ""
    # Deduplicate identical translated parts (e.g. merged holidays)
    deduped = list(dict.fromkeys(parts))
    return " · ".join(deduped)


def nearest_holiday_date(target: civil_date, english: dict, max_gap: int = 4):
    """Find the closest real holiday within ±max_gap days to label substituted bridge days cleanly."""
    for delta in range(1, max_gap + 1):
        for cand in (target - timedelta(days=delta), target + timedelta(days=delta)):
            name = english.get(cand)
            if name and not is_substituted(name) and not name.endswith("(observed)"):
                return cand
    return None


def generate(code: str):
    options = dict(
        years=YEARS,
        subdiv={"GB": "ENG", "CA": "ON"}.get(code),
    )
    public = holidays.country_holidays(code, language="en_US", **options)
    extras = {"US": "unofficial", "HK": "optional", "UA": "workday"}.get(code)
    languages = [
        lang for lang in LANGUAGES
        if lang in public.supported_languages or lang in ("zh_CN", "zh_TW")
    ]
    calendars = {}
    for lang in languages:
        if lang not in public.supported_languages:
            continue
        days = holidays.country_holidays(code, language=lang, **options)
        if extras:
            other = holidays.country_holidays(code, categories=extras, language=lang, **options)
            for date in other.keys() - days.keys():
                days[date] = other[date]
        if code == "CN":
            for year, periods in CN_BREAKS.items():
                for month, first, last, festival in periods:
                    label = days[civil_date(year, month, festival)]
                    for day in range(first, last + 1):
                        if month == 2 and day == festival - 1:  # keep New Year's Eve
                            continue
                        target = civil_date(year, month, day)
                        dict.pop(days, target, None)
                        days[target] = label
        calendars[lang] = days

    english = calendars["en_US"]
    # Collapse verbose "Day off (substituted from MM/DD/YYYY)" rows to concise labels.
    substituted_dates = {d for d, nm in english.items() if is_substituted(nm)}
    for d in sorted(substituted_dates):
        anchor = nearest_holiday_date(d, english)
        for lang, cal in calendars.items():
            replacement = (
                cal[anchor] if anchor is not None and anchor in cal
                else {"zh_CN": "调休", "zh_TW": "調休", "zh_HK": "調休"}.get(lang, "Day off")
            )
            dict.pop(cal, d, None)
            cal[d] = replacement

    names, rows = {}, []
    for date in sorted(english.keys() | public.weekend_workdays):
        if date.year not in YEARS:
            continue
        if date in public.weekend_workdays:
            rows.append(f"{date} W -1")
            continue
        en_name = english[date]
        zh_cn_fallback = translate_zh(en_name)
        translations = []
        for lang in languages:
            if lang in calendars:
                val = calendars[lang].get(date, "")
                # Clean "; " separator for readability in Chinese locales too
                translations.append(val)
            elif lang == "zh_CN":
                translations.append(zh_cn_fallback)
            elif lang == "zh_TW":
                src = calendars["zh_CN"].get(date, "") if "zh_CN" in calendars else zh_cn_fallback
                translations.append(src.translate(S2T) if src else "")
            else:
                translations.append("")
        index = names.setdefault(tuple(translations), len(names))
        is_pub = date in public or code in {"CN", "HK", "UA"}
        if not is_pub:
            kind = "F"
        elif date in substituted_dates or is_observed_or_substitute(en_name):
            kind = "R"
        else:
            kind = "H"
        rows.append(f"{date} {kind} {index}")

    with (ROOT / f"{code}.txt").open("w", encoding="utf-8") as file:
        print(*languages, file=file)
        for labels in names:
            print(*labels, sep="|", file=file)
        print(file=file)
        print(*rows, sep="\n", file=file)


if __name__ == "__main__":
    for region in REGIONS:
        generate(region)
