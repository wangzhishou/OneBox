/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.translator.domain

import kotlinx.serialization.Serializable

enum class TranslationLanguage(val code: String, val promptName: String) {
    AUTO("auto", "the detected source language"),
    CHINESE("zh", "Simplified Chinese"),
    CHINESE_TRADITIONAL("zh-Hant", "Traditional Chinese"),
    ENGLISH("en", "English"),
    JAPANESE("ja", "Japanese"),
    KOREAN("ko", "Korean"),
    FRENCH("fr", "French"),
    GERMAN("de", "German"),
    SPANISH("es", "Spanish"),
    PORTUGUESE("pt", "Portuguese"),
    ITALIAN("it", "Italian"),
    DUTCH("nl", "Dutch"),
    RUSSIAN("ru", "Russian"),
    UKRAINIAN("uk", "Ukrainian"),
    ARABIC("ar", "Arabic"),
    HINDI("hi", "Hindi"),
    INDONESIAN("id", "Indonesian"),
    VIETNAMESE("vi", "Vietnamese"),
    THAI("th", "Thai"),
    TURKISH("tr", "Turkish"),
    FILIPINO("fil", "Filipino"),
    MALAY("ms", "Malay"),
    POLISH("pl", "Polish"),
    CZECH("cs", "Czech"),
    KHMER("km", "Khmer"),
    BURMESE("my", "Burmese"),
    PERSIAN("fa", "Persian"),
    GUJARATI("gu", "Gujarati"),
    URDU("ur", "Urdu"),
    TELUGU("te", "Telugu"),
    MARATHI("mr", "Marathi"),
    HEBREW("he", "Hebrew"),
    BENGALI("bn", "Bengali"),
    TAMIL("ta", "Tamil"),
    TIBETAN("bo", "Tibetan"),
    TRADITIONAL_MONGOLIAN("mn", "Traditional Mongolian"),
    CANTONESE("yue", "Cantonese"),
    ARABIC_KAZAKH("kk", "Arabic Kazakh"),
    UYGHUR("ug", "Uyghur"),
    GREEK("el", "Greek"),
    ROMANIAN("ro", "Romanian"),
    HUNGARIAN("hu", "Hungarian"),
    BULGARIAN("bg", "Bulgarian"),
    SERBIAN("sr", "Serbian"),
    CROATIAN("hr", "Croatian"),
    SLOVAK("sk", "Slovak"),
    SLOVENIAN("sl", "Slovenian"),
    ALBANIAN("sq", "Albanian"),
    MACEDONIAN("mk", "Macedonian"),
    BELARUSIAN("be", "Belarusian"),
    LITHUANIAN("lt", "Lithuanian"),
    LATVIAN("lv", "Latvian"),
    ESTONIAN("et", "Estonian"),
    FINNISH("fi", "Finnish"),
    SWEDISH("sv", "Swedish"),
    DANISH("da", "Danish"),
    NORWEGIAN("nb", "Norwegian"),
    NORWEGIAN_NYNORSK("nn", "Norwegian Nynorsk"),
    ICELANDIC("is", "Icelandic"),
    IRISH("ga", "Irish"),
    SCOTTISH_GAELIC("gd", "Scottish Gaelic"),
    WELSH("cy", "Welsh"),
    CATALAN("ca", "Catalan"),
    GALICIAN("gl", "Galician"),
    BASQUE("eu", "Basque"),
    AFRIKAANS("af", "Afrikaans"),
    LUXEMBOURGISH("lb", "Luxembourgish"),
    MALTESE("mt", "Maltese"),
    ESPERANTO("eo", "Esperanto"),
    YIDDISH("yi", "Yiddish"),
    ARMENIAN("hy", "Armenian"),
    GEORGIAN("ka", "Georgian"),
    AZERBAIJANI("az", "Azerbaijani"),
    UZBEK("uz", "Uzbek"),
    KYRGYZ("ky", "Kyrgyz"),
    TURKMEN("tk", "Turkmen"),
    TAJIK("tg", "Tajik"),
    TATAR("tt", "Tatar"),
    BASHKIR("ba", "Bashkir"),
    KURDISH("ku", "Kurdish"),
    CENTRAL_KURDISH("ckb", "Central Kurdish"),
    PASHTO("ps", "Pashto"),
    NEPALI("ne", "Nepali"),
    SINHALA("si", "Sinhala"),
    PUNJABI("pa", "Punjabi"),
    SINDHI("sd", "Sindhi"),
    ASSAMESE("as", "Assamese"),
    ODIA("or", "Odia"),
    KANNADA("kn", "Kannada"),
    MALAYALAM("ml", "Malayalam"),
    SANSKRIT("sa", "Sanskrit"),
    LAO("lo", "Lao"),
    JAVANESE("jv", "Javanese"),
    SUNDANESE("su", "Sundanese"),
    CEBUANO("ceb", "Cebuano"),
    WARAY("war", "Waray"),
    SWAHILI("sw", "Swahili"),
    AMHARIC("am", "Amharic"),
    SOMALI("so", "Somali"),
    MALAGASY("mg", "Malagasy"),
    HAITIAN_CREOLE("ht", "Haitian Creole"),
    CYRILLIC_KAZAKH("kk-Cyrl", "Cyrillic Kazakh"),
    CYRILLIC_MONGOLIAN("mn-Cyrl", "Cyrillic Mongolian"),
}

enum class TranslationModelMode {
    FAST,
    DEFAULT,
    LOCAL,
}

@Serializable
data class TranslationRecord(
    val id: String,
    val sourceText: String,
    val translatedText: String,
    val sourceLanguage: TranslationLanguage,
    val targetLanguage: TranslationLanguage,
    val modelName: String,
    val createdAt: Long,
    val isFavorite: Boolean = false,
)

data class TranslationResult(
    val record: TranslationRecord,
)

sealed interface TranslationFailure {
    data class Message(val reason: String) : TranslationFailure
    data object LocalModelMissing : TranslationFailure
    data object LocalModelUnsupported : TranslationFailure
    data object LoginRequired : TranslationFailure
    data object NoPoints : TranslationFailure
}

sealed interface TranslationOutcome {
    data class Success(val result: TranslationResult) : TranslationOutcome
    data class Failed(val failure: TranslationFailure) : TranslationOutcome
}
