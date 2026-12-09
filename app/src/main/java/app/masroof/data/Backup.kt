package app.masroof.data

import android.content.Context
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Backup, restore and export. There is no Masroof server: the user picks where the
 * file goes (their Google Drive folder, the phone, a USB stick). Backups are encrypted
 * with the user's password (AES-256-GCM, key from PBKDF2).
 */
object Backup {
    private const val MAGIC = "MASROOF1"

    private fun key(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, 120_000, 256)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }

    private fun encrypt(plain: ByteArray, password: String): ByteArray {
        val rnd = SecureRandom()
        val salt = ByteArray(16).also(rnd::nextBytes)
        val iv = ByteArray(12).also(rnd::nextBytes)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
        return MAGIC.toByteArray() + salt + iv + c.doFinal(plain)
    }

    private fun decrypt(data: ByteArray, password: String): ByteArray {
        val m = MAGIC.toByteArray()
        require(data.size > m.size + 28 && data.copyOfRange(0, m.size).contentEquals(m)) { "Not a Masroof backup" }
        val salt = data.copyOfRange(m.size, m.size + 16)
        val iv = data.copyOfRange(m.size + 16, m.size + 28)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
        return c.doFinal(data.copyOfRange(m.size + 28, data.size))
    }

    // ---------- JSON mapping ----------

    private fun JSONObject.optLongOrNull(k: String): Long? = if (has(k) && !isNull(k)) getLong(k) else null
    private fun JSONObject.optIntOrNull(k: String): Int? = if (has(k) && !isNull(k)) getInt(k) else null
    private fun JSONObject.optStr(k: String): String? = if (has(k) && !isNull(k)) getString(k) else null

    private fun txnJson(t: Txn) = JSONObject().apply {
        put("id", t.id); put("amountMinor", t.amountMinor); put("currency", t.currency); put("merchant", t.merchant)
        put("categoryId", t.categoryId ?: JSONObject.NULL); put("kind", t.kind.name); put("sender", t.sender ?: JSONObject.NULL)
        put("card", t.card ?: JSONObject.NULL); put("time", t.time); put("rawText", t.rawText ?: JSONObject.NULL)
        put("smsKey", t.smsKey ?: JSONObject.NULL); put("needsReview", t.needsReview); put("reviewReason", t.reviewReason?.name ?: JSONObject.NULL)
        put("note", t.note ?: JSONObject.NULL); put("myShareMinor", t.myShareMinor ?: JSONObject.NULL); put("tags", t.tags)
        put("paidBy", t.paidBy ?: JSONObject.NULL); put("owed", t.owed)
    }

    private fun txnFrom(o: JSONObject) = Txn(
        id = o.getLong("id"), amountMinor = o.getLong("amountMinor"), currency = o.optString("currency", app.masroof.ui.Money.defaultCurrency),
        merchant = o.getString("merchant"), categoryId = o.optLongOrNull("categoryId"), kind = TxnKind.valueOf(o.getString("kind")),
        sender = o.optStr("sender"), card = o.optStr("card"), time = o.getLong("time"), rawText = o.optStr("rawText"),
        smsKey = o.optStr("smsKey"), needsReview = o.optBoolean("needsReview"),
        reviewReason = o.optStr("reviewReason")?.let { ReviewReason.valueOf(it) }, note = o.optStr("note"),
        myShareMinor = o.optLongOrNull("myShareMinor"), tags = o.optString("tags", ""), paidBy = o.optStr("paidBy"), owed = o.optString("owed", ""),
    )

    private fun catJson(c: Category) = JSONObject().apply {
        put("id", c.id); put("name", c.name); put("nameAr", c.nameAr); put("color", c.color); put("limitMinor", c.limitMinor)
        put("sort", c.sort); put("key", c.key ?: JSONObject.NULL); put("icon", c.icon); put("parentId", c.parentId ?: JSONObject.NULL); put("hidden", c.hidden)
    }

    private fun catFrom(o: JSONObject) = Category(
        id = o.getLong("id"), name = o.getString("name"), nameAr = o.getString("nameAr"), color = o.getLong("color"),
        limitMinor = o.optLong("limitMinor"), sort = o.optInt("sort"), key = o.optStr("key"), icon = o.optString("icon", "other"),
        parentId = o.optLongOrNull("parentId"), hidden = o.optBoolean("hidden"),
    )

    private fun <T> arr(list: List<T>, f: (T) -> JSONObject) = JSONArray().apply { list.forEach { put(f(it)) } }
    private fun <T> list(a: JSONArray?, f: (JSONObject) -> T): List<T> =
        if (a == null) emptyList() else (0 until a.length()).map { f(a.getJSONObject(it)) }

    suspend fun toJson(repo: Repository): JSONObject {
        val d = repo.dao
        return JSONObject().apply {
            put("version", 2)
            put("transactions", arr(d.allTxnsNow(), ::txnJson))
            put("categories", arr(d.categoriesNow(), ::catJson))
            put("rules", arr(d.rulesNow()) { r -> JSONObject().put("id", r.id).put("pattern", r.pattern).put("categoryId", r.categoryId).put("source", r.source.name) })
            put("accounts", arr(d.accountsNow()) { a ->
                JSONObject().put("sender", a.sender).put("displayName", a.displayName).put("enabled", a.enabled).put("parsedCount", a.parsedCount)
                    .put("unreadableCount", a.unreadableCount).put("lastSeen", a.lastSeen).put("kind", a.kind)
            })
            put("templates", arr(d.templatesNow()) { t ->
                JSONObject().put("id", t.id).put("sender", t.sender).put("regex", t.regex).put("kind", t.kind.name).put("amountGroup", t.amountGroup)
                    .put("merchantGroup", t.merchantGroup).put("cardGroup", t.cardGroup).put("sample", t.sample)
            })
            put("goals", arr(d.goalsNow()) { g ->
                JSONObject().put("id", g.id).put("name", g.name).put("icon", g.icon).put("targetMinor", g.targetMinor).put("savedMinor", g.savedMinor)
                    .put("deadlineDay", g.deadlineDay ?: JSONObject.NULL).put("sort", g.sort)
            })
            put("bills", arr(d.billsNow()) { b ->
                JSONObject().put("id", b.id).put("name", b.name).put("amountMinor", b.amountMinor).put("dayOfMonth", b.dayOfMonth)
                    .put("categoryId", b.categoryId ?: JSONObject.NULL).put("subscription", b.subscription).put("merchantKey", b.merchantKey ?: JSONObject.NULL)
                    .put("previousMinor", b.previousMinor ?: JSONObject.NULL).put("dismissed", b.dismissed).put("confirmed", b.confirmed)
            })
            put("seasons", arr(d.seasonsNow()) { s ->
                JSONObject().put("id", s.id).put("key", s.key).put("name", s.name).put("nameAr", s.nameAr).put("totalMinor", s.totalMinor)
                    .put("savedMinor", s.savedMinor).put("lines", s.lines).put("startDay", s.startDay ?: JSONObject.NULL)
            })
            put("smartRules", arr(d.allSmartRulesNow()) { r ->
                JSONObject().put("id", r.id).put("name", r.name).put("merchantContains", r.merchantContains ?: JSONObject.NULL)
                    .put("minMinor", r.minMinor ?: JSONObject.NULL).put("maxMinor", r.maxMinor ?: JSONObject.NULL)
                    .put("dayOfWeek", r.dayOfWeek ?: JSONObject.NULL).put("sender", r.sender ?: JSONObject.NULL)
                    .put("setCategoryId", r.setCategoryId ?: JSONObject.NULL).put("setKind", r.setKind?.name ?: JSONObject.NULL)
                    .put("addTag", r.addTag ?: JSONObject.NULL).put("enabled", r.enabled)
            })
        }
    }

    suspend fun fromJson(repo: Repository, o: JSONObject) {
        val d = repo.dao
        d.restoreCategories(list(o.optJSONArray("categories"), ::catFrom))
        d.restoreRules(list(o.optJSONArray("rules")) { Rule(it.getLong("id"), it.getString("pattern"), it.getLong("categoryId"), RuleSource.valueOf(it.getString("source"))) })
        d.restoreAccounts(list(o.optJSONArray("accounts")) {
            Account(it.getString("sender"), it.getString("displayName"), it.optBoolean("enabled", true), it.optInt("parsedCount"),
                it.optInt("unreadableCount"), it.optLong("lastSeen"), it.optString("kind", "BANK"))
        })
        d.restoreTemplates(list(o.optJSONArray("templates")) {
            BankTemplate(it.getLong("id"), it.getString("sender"), it.getString("regex"), TxnKind.valueOf(it.getString("kind")),
                it.getInt("amountGroup"), it.getInt("merchantGroup"), it.getInt("cardGroup"), it.getString("sample"))
        })
        d.restoreTxns(list(o.optJSONArray("transactions"), ::txnFrom))
        d.restoreGoals(list(o.optJSONArray("goals")) {
            Goal(it.getLong("id"), it.getString("name"), it.optString("icon", "plane"), it.getLong("targetMinor"), it.optLong("savedMinor"),
                it.optLongOrNull("deadlineDay"), it.optInt("sort"))
        })
        d.restoreBills(list(o.optJSONArray("bills")) {
            Bill(it.getLong("id"), it.getString("name"), it.getLong("amountMinor"), it.getInt("dayOfMonth"), it.optLongOrNull("categoryId"),
                it.optBoolean("subscription"), it.optStr("merchantKey"), it.optLongOrNull("previousMinor"), it.optBoolean("dismissed"), it.optBoolean("confirmed", true))
        })
        d.restoreSeasons(list(o.optJSONArray("seasons")) {
            SeasonPlan(it.getLong("id"), it.getString("key"), it.getString("name"), it.getString("nameAr"), it.getLong("totalMinor"),
                it.optLong("savedMinor"), it.optString("lines", ""), it.optLongOrNull("startDay"))
        })
        d.restoreSmartRules(list(o.optJSONArray("smartRules")) {
            SmartRule(it.getLong("id"), it.getString("name"), it.optStr("merchantContains"), it.optLongOrNull("minMinor"), it.optLongOrNull("maxMinor"),
                it.optIntOrNull("dayOfWeek"), it.optStr("sender"), it.optLongOrNull("setCategoryId"),
                it.optStr("setKind")?.let { k -> TxnKind.valueOf(k) }, it.optStr("addTag"), it.optBoolean("enabled", true))
        })
    }

    suspend fun write(context: Context, repo: Repository, uri: Uri, password: String) {
        val bytes = encrypt(toJson(repo).toString().toByteArray(Charsets.UTF_8), password)
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes) } ?: error("Can't open file")
        repo.settings.update { it.copy(lastBackup = System.currentTimeMillis()) }
    }

    suspend fun restore(context: Context, repo: Repository, uri: Uri, password: String) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("Can't open file")
        fromJson(repo, JSONObject(String(decrypt(bytes, password), Charsets.UTF_8)))
    }

    suspend fun exportCsv(context: Context, repo: Repository, uri: Uri) {
        val cats = repo.dao.categoriesNow().associateBy { it.id }
        val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
        fun esc(s: String?) = "\"" + (s ?: "").replace("\"", "\"\"") + "\""
        val sb = StringBuilder("date,merchant,amount,currency,kind,category,account,card,tags,note\n")
        repo.dao.allTxnsNow().sortedBy { it.time }.forEach { t ->
            val date = Instant.ofEpochMilli(t.time).atZone(ZoneId.systemDefault()).format(fmt)
            sb.append(listOf(esc(date), esc(t.merchant), "%.2f".format(java.util.Locale.US, t.amountMinor / 100.0), t.currency, t.kind.name,
                esc(cats[t.categoryId]?.name), esc(t.sender), esc(t.card), esc(t.tags), esc(t.note)).joinToString(",")).append('\n')
        }
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(("﻿" + sb).toByteArray(Charsets.UTF_8)) }
    }

    /** One-page-per-section PDF of the current cycle: totals by category, then every purchase. */
    suspend fun exportPdf(context: Context, repo: Repository, uri: Uri) {
        val cycle = repo.cycle()
        val txns = repo.dao.txnsBetweenNow(cycle.startMillis, cycle.endMillis).sortedBy { it.time }
        val cats = repo.dao.categoriesNow()
        val doc = PdfDocument()
        val title = Paint().apply { textSize = 20f; isFakeBoldText = true }
        val body = Paint().apply { textSize = 11f }
        val bold = Paint().apply { textSize = 11f; isFakeBoldText = true }
        var pageNo = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNo).create())
        var y = 60f
        fun line(text: String, p: Paint, right: String? = null) {
            if (y > 800) {
                doc.finishPage(page); pageNo++
                page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNo).create()); y = 50f
            }
            page.canvas.drawText(text, 40f, y, p)
            if (right != null) page.canvas.drawText(right, 555f - p.measureText(right), y, p)
            y += p.textSize + 7f
        }
        val cur = repo.settings.prefs.value.currency
        fun money(m: Long) = "$cur %,.2f".format(java.util.Locale.US, m / 100.0)
        line("Masroof · ${cycle.start} – ${cycle.end.minusDays(1)}", title); y += 8
        line("Spent", bold, money(spentOf(txns)))
        line("Budget", bold, money(repo.effectiveBudget())); y += 10
        line("By category", title)
        txns.groupBy { it.categoryId }.mapValues { spentOf(it.value) }.toList().sortedByDescending { it.second }.forEach { (cid, v) ->
            line(cats.firstOrNull { it.id == cid }?.name ?: "Not sorted", body, money(v))
        }
        y += 10; line("Purchases", title)
        val df = DateTimeFormatter.ofPattern("d MMM")
        txns.forEach { t ->
            line("${Repository.dayOf(t.time).format(df)}   ${t.merchant.take(40)}", body, (if (t.kind == TxnKind.REFUND) "+" else "") + money(t.countedMinor))
        }
        doc.finishPage(page)
        context.contentResolver.openOutputStream(uri, "wt")?.use { doc.writeTo(it) }
        doc.close()
    }
}
