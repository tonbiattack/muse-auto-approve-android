package com.tonbiattack.museautoapprove.engine

import com.tonbiattack.museautoapprove.core.Hosts
import com.tonbiattack.museautoapprove.data.ApprovalKind

/**
 * カード本文を判定用の情報に分解する。参考実装の `parseCard` と同じ規則。
 *
 * - サイトはタイトル（最初の ? / ？ より前）が「アクセス系の動詞」を含む場合だけ取り出す。
 * - チャット名は「このタスクは…から」等の定型文から取る。
 * - アップロードカードは policy が [UPLOAD_POLICY] のとき、宛先サイトを [site] に入れる。
 */
object CardParser {

    const val UPLOAD_POLICY = "connector.browser.page.upload"

    private val HOST_RE = Regex("""(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,}""", RegexOption.IGNORE_CASE)
    private val QUOTED_RE = Regex("""[「『“"]([^」』”"]+)[」』”"]""")

    private val ACCESS_RE = Regex(
        """(存取|訪問|访问|開啟|打開|打开|前往|瀏覽|浏览|アクセス|閲覧|接続|開く|開きます|\b(?:access|visit|open|browse)\b)""",
        RegexOption.IGNORE_CASE,
    )

    private val CHAT_RES = listOf(
        Regex("""此任務來自([^。]*)。"""),
        Regex("""此任务来自([^。]*)。"""),
        Regex("""這是針對排定的([^。]*)任務。"""),
        Regex("""这是预定任务([^。]*)。"""),
        Regex("""this task (?:is |comes |came )?from ([^.]*)\.""", RegexOption.IGNORE_CASE),
        Regex("""this is for the scheduled task ([^.]*)\.""", RegexOption.IGNORE_CASE),
        Regex("""このタスクは([^。]*)から"""),
        Regex("""このタスクは([^。]*)のため"""),
        Regex("""これは([^。]*)という予定"""),
        Regex("""(?:予定|スケジュール)されたタスク[「『“"]([^」』”"]+)[」』”"]"""),
    )

    fun parse(text: String?, heading: String?, policy: String?, site: String?): ParsedCard {
        val body = Hosts.clean(text)
        val headingText = Hosts.clean(heading)
        val title = if (headingText.isNotEmpty()) {
            headingText
        } else {
            body.substringBefore('?').substringBefore('？')
        }.take(120).trim()

        val accessIntent = ACCESS_RE.containsMatchIn(title)
        val host = if (accessIntent) {
            HOST_RE.find(title)?.value.orEmpty().lowercase()
        } else {
            ""
        }

        var chat = ""
        for (pattern in CHAT_RES) {
            val match = pattern.find(body) ?: continue
            val raw = match.groupValues.getOrNull(1).orEmpty()
            val quoted = QUOTED_RE.find(raw)
            chat = Hosts.clean(quoted?.groupValues?.getOrNull(1) ?: raw)
            if (chat.isNotEmpty()) break
        }

        val policyText = policy.orEmpty().trim()
        val uploadIntent = policyText == UPLOAD_POLICY
        val uploadSite = if (uploadIntent) Hosts.normalize(site) else ""
        val hasTitle = title.isNotEmpty()

        // fail-closed: 明示的な根拠が揃ったカードだけを NAVIGATION / UPLOAD / ACTION とし、
        // 情報不足・矛盾・根拠のない本文は UNKNOWN にして自動承認の対象から外す。
        var missingInfo = false
        var ambiguous = false
        val kind: ApprovalKind
        val action: String
        when {
            accessIntent && uploadIntent -> {
                ambiguous = true
                kind = ApprovalKind.UNKNOWN
                action = title
            }
            host.isNotEmpty() -> {
                kind = ApprovalKind.NAVIGATION
                action = ""
            }
            uploadIntent -> {
                if (uploadSite.isEmpty()) {
                    missingInfo = true
                    kind = ApprovalKind.UNKNOWN
                    action = title
                } else {
                    kind = ApprovalKind.UPLOAD
                    action = ""
                }
            }
            accessIntent -> {
                // 「〜にアクセス」と書いてあるのに宛先ホストが取れない。
                missingInfo = true
                kind = ApprovalKind.UNKNOWN
                action = title
            }
            policyText.isNotEmpty() -> {
                if (hasTitle) {
                    kind = ApprovalKind.ACTION
                    action = title
                } else {
                    missingInfo = true
                    kind = ApprovalKind.UNKNOWN
                    action = ""
                }
            }
            else -> {
                kind = ApprovalKind.UNKNOWN
                action = title
            }
        }

        return ParsedCard(
            host = host,
            chat = chat,
            title = title,
            action = action,
            policy = if (host.isEmpty() || ambiguous) policyText else "",
            site = uploadSite,
            kind = kind,
            body = body,
            missingInfo = missingInfo,
            ambiguous = ambiguous,
        )
    }
}
