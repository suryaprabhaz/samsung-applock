package com.rizz.rock

// A single order. No usage-stats permission, persistent launch tracking or remote lookup.
private val hints=listOf(
    92 to listOf("bank","paytm","phonepe","wallet","paypal","gpay","google.android.apps.nbu.paisa","authenticator","password","bitwarden","finance","1password"),
    87 to listOf("whatsapp","signal","telegram","snapchat","instagram","messag","messenger","twitter","tiktok","discord","chat","facebook"),
    81 to listOf("gallery","photo","mail","outlook","proton","drive","secure","vault","keep","notes","health","contacts","file","document"),
    48 to listOf("browser","chrome","firefox","calendar","camera","amazon","shopping","maps")
)
fun prioritize(entries:List<Entry>,rules:Set<String>,history:List<String>):List<Entry> {
    val counts=history.groupingBy {it}.eachCount()
    return entries.distinctBy {it.id}.map { entry ->
        val text=(entry.id+" "+entry.label).lowercase()
        val score=hints.firstOrNull { (_,words) -> words.any(text::contains) }?.first ?: 0
        val activity=(counts[entry.id] ?: 0).coerceAtMost(6)*4
        entry to score+activity+(if(entry.id in rules) 120 else 0)
    }.sortedWith(compareByDescending<Pair<Entry,Int>> { it.second }
        .thenBy {it.first.label.lowercase()}.thenBy {it.first.id}).map { it.first }
}
