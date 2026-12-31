package com.tonbiattack.museautoapprove.engine

/**
 * 承認カードの判定に使う正規表現。参考実装の shared.js と同じ並び・同じ意味を持つ。
 *
 * ページへ注入する JS は DOM の走査とクリックだけを担当し、許可/拒否ボタンの判定文字列は
 * ここを正本として [com.tonbiattack.museautoapprove.MuseController] から JSON で渡す。
 */
object Patterns {

    private val IGNORE_CASE = setOf(RegexOption.IGNORE_CASE)

    /** 「常に許可」系のボタン。末尾固定なので「常に許可しない」「常に許可済み」には一致しない。 */
    val ALWAYS: Regex = Regex(
        """^(?:一律允許|永久允許|總是允許|始終允許|永遠允許|一律允许|永久允许|总是允许|始终允许|always allow|allow always)|^(?!.*すべて).*常に許可(?:する)?$""",
        IGNORE_CASE,
    )

    /** 「今回だけ」系のボタン。 */
    val ONCE: Regex = Regex(
        """^(?:(?:允許|允许|allow)(?: ?(?:一次|本次|此次|once|this time))?|許可(?:する)?|(?:1|一)回だけ許可(?:する)?|今回(?:だけ|のみ)?許可(?:する)?|一度だけ許可(?:する)?)$""",
        IGNORE_CASE,
    )

    /** 拒否ボタン。「キャンセル」「やめる」は通常のダイアログにもあるので含めない。 */
    val DENY: Regex = Regex(
        """^(?:拒絕|拒绝|不允許|不允许|不要|不发|封鎖|阻擋|deny|reject|block|decline|don['’]t |do not |(?:この(?:サイト|タスク)を)?(?:許可|承認)しない|却下(?:する)?|拒否(?:する)?)""",
        IGNORE_CASE,
    )

    /** カード本文がサイト・権限・許可の話か。DOM の目印が無いときの誤クリック防止に使う。 */
    val CONTEXT: Regex = Regex(
        """(網域|域名|網路|网络|網站|网站|連線|连接|存取|访问|外聯|外联|請求|请求|審批|审批|核准|批准|權限|权限|瀏覽器|浏览器|許可|承認|アクセス|サイト|ウェブ|ブラウザ|接続|権限|リクエスト|ドメイン|ネットワーク|読み取り|書き込み|approv|domain|network|website|egress|request|access|permission|browser|https?:\/\/)""",
        IGNORE_CASE,
    )

    /** お金が動く操作。「今回だけ」以外では自動承認しない。 */
    val PURCHASE: Regex = Regex(
        """(結帳|下訂單|購買|结账|结帐|下单|购买|想买|購入|注文|決済|支払|支払い|送金|振込|チャージ|課金|チェックアウト|買う|check ?out|place (?:an )?order|purchase|\bbuy\b|\bpay\b|payment|checkout|subscribe|subscription|transfer (?:money|funds)|\bwire\b|결제|구매|주문|송금)""",
        IGNORE_CASE,
    )

    /** 破壊的な操作。設定に関係なく自動承認しない。 */
    val DESTRUCTIVE: Regex = Regex(
        """(削除|消去|破棄|上書き|初期化|ゴミ箱|リセット|無効化|取り消し|删除|刪除|清除|覆寫|覆盖|格式化|清空|重置|撤销|撤銷|\bdelete\b|\bremove\b|\btrash\b|\bdestroy\b|\bwipe\b|\boverwrite\b|\berase\b|\bdrop\b|\btruncate\b|\bpurge\b|\breset\b|\brevoke\b|\buninstall\b|\bdeactivate\b|삭제|초기화|제거)""",
        IGNORE_CASE,
    )

    /**
     * 機密情報・認証情報。これを含む承認は、送信・共有・アップロードの文脈に限らず
     * 自動承認しない（誤って外部へ出さないため安全側に倒す）。
     */
    val SENSITIVE: Regex = Regex(
        """(パスワード|合言葉|認証情報|認証コード|秘密鍵|アクセストークン|アクセスキー|APIキー|クレジットカード|カード番号|銀行口座|口座番号|マイナンバー|個人情報|生年月日|免許証|パスポート|暗証番号|ワンタイム|password|passcode|credential|secret key|api[ _-]?key|access[ _-]?token|refresh[ _-]?token|bearer|private key|credit card|card number|bank account|social security|\bssn\b|passport|personal data|\bpii\b|\botp\b|two[- ]factor|2fa|비밀번호|비밀 키|신용카드|주민등록)""",
        IGNORE_CASE,
    )
}
