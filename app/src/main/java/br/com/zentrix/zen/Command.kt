package br.com.zentrix.zen

import java.text.Normalizer

/** Comandos que o proprio aparelho executa, sem IA e sem internet. */
sealed interface Command {
    data class Torch(val on: Boolean) : Command
    data object Battery : Command
    data object Time : Command
    data object Date : Command
    data object Help : Command
    data class Alarm(val hour: Int, val minute: Int) : Command
    data class Timer(val seconds: Int) : Command
    data class Volume(val up: Boolean) : Command
    data class Route(val place: String) : Command
    data class Search(val query: String) : Command
    data class Dial(val number: String) : Command
    data class Site(val address: String) : Command
    data object Camera : Command
    data object Settings : Command
    data class OpenApp(val name: String) : Command

    companion object {
        private val prefix = Regex("^((ei|ok|ola|oi)\\s+)?(zen\\b[\\s,.!:]*)?(por favor[\\s,]+)?")
        private val suffix = Regex("([\\s,]+(por favor|zen))?[\\s.!?]*$")

        private val aliases = mapOf(
            "zap" to "whatsapp", "whats" to "whatsapp", "zapzap" to "whatsapp",
            "insta" to "instagram", "face" to "facebook",
        )

        /** Minusculas e sem acentos, para comparar o que foi dito ou digitado. */
        fun normalize(text: String): String =
            Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
                .replace(Regex("\\p{Mn}+"), "")
                .trim()

        /** Devolve null quando o texto e conversa, e nao um comando. */
        fun parse(text: String): Command? {
            val t = normalize(text).replace(prefix, "").replace(suffix, "")

            Regex("^(liga|ligue|ligar|acende|acenda|acender|desliga|desligue|desligar|apaga|apague|apagar) (a )?lanterna$")
                .find(t)?.let {
                    val verb = it.groupValues[1]
                    return Torch(!verb.startsWith("desl") && !verb.startsWith("apag"))
                }
            if (Regex("^((quanto|quanta|qual)( e| esta)?( a| o| de| tem de| tenho de)?|como esta a|nivel da|ver a) ?(nivel da |carga da )?bateria( do celular)?$").matches(t)) return Battery
            if (Regex("^(que horas sao|que hora e|que horas e)( agora)?$").matches(t)) return Time

            if (Regex("^(que dia e hoje|que dia e|qual a data( de hoje)?|data de hoje)$").matches(t)) return Date
            if (Regex("^(ajuda|o que voce (faz|sabe fazer|pode fazer)|quais (sao )?(os )?comandos|comandos)$").matches(t)) return Help
            Regex("^(?:(?:crie|criar|coloque|colocar|defina|definir|programe|ative) (?:um |o )?(?:alarme|despertador)|me acorde|me desperte|desperte me) (?:para |pra )?(?:as |a )?(\\d{1,2})(?:(?::|h| horas? e | e | horas? ?)(\\d{1,2}|meia)?)?(?: horas?)?$")
                .find(t)?.let {
                    val hour = it.groupValues[1].toInt()
                    val minute = if (it.groupValues[2] == "meia") 30 else it.groupValues[2].toIntOrNull() ?: 0
                    return if (hour in 0..23 && minute in 0..59) Alarm(hour, minute) else null
                }
            Regex("^(?:(?:crie|coloque|inicie|defina) (?:um )?)?(?:timer|temporizador|cronometro) (?:de |para )?(\\d{1,4}) (segundo|minuto|hora)s?$")
                .find(t)?.let {
                    val unit = when (it.groupValues[2]) { "hora" -> 3600; "minuto" -> 60; else -> 1 }
                    val seconds = it.groupValues[1].toInt() * unit
                    return if (seconds in 1..86400) Timer(seconds) else null
                }
            Regex("^(aumenta|aumente|aumentar|abaixa|abaixe|abaixar|diminui|diminua|diminuir) (o )?(volume|som)$")
                .find(t)?.let { return Volume(it.groupValues[1].startsWith("aument")) }
            Regex("^(?:como (?:eu )?(?:chego|chegar)|navegue|navegar|me leve|rota|tracar rota|trace a rota) (?:para |pra |ate |ao |a |na |no )(.+)$")
                .find(t)?.let { return Route(it.groupValues[1]) }
            Regex("^(?:pesquise|pesquisar|pesquisa|procure|busque) (?:na internet |no google )?(?:por |sobre )?(.+)$")
                .find(t)?.let { return Search(it.groupValues[1]) }
            Regex("^(?:ligue|ligar|liga|disque|discar) (?:para (?:o numero )?)?([+\\d][\\d ()-]{2,})$")
                .find(t)?.let { return Dial(it.groupValues[1].filter { c -> c.isDigit() || c == '+' }) }

            val target = Regex("^(?:abra|abrir|abre|inicie|iniciar) (?:o |a |os |as )?(?:aplicativo |app |site )?(?:do |da |de )?(.+)$")
                .find(t)?.groupValues?.get(1) ?: return null
            return when {
                target == "camera" -> Camera
                target == "configuracoes" || target == "ajustes do celular" -> Settings
                Regex("^[a-z0-9-]+(\\.[a-z0-9-]+)+(/\\S*)?$").matches(target) -> Site(target)
                target.split(" ").size <= 3 -> OpenApp(aliases[target] ?: target)
                else -> null
            }
        }
    }
}
