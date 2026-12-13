package br.com.zentrix.zen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CommandTest {
    private fun check(expected: Command, text: String) = assertEquals(text, expected, Command.parse(text))

    @Test
    fun entendeComandos() {
        check(Command.OpenApp("whatsapp"), "ZEN, abra o WhatsApp.")
        check(Command.Torch(true), "Ligar a lanterna")
        check(Command.Torch(false), "apague a lanterna, por favor")
        check(Command.Battery, "Qual é a bateria?")
        check(Command.Battery, "como está a bateria")
        check(Command.Time, "Zen, que horas são?")
        check(Command.Alarm(7, 30), "crie um alarme para as 7 e meia")
        check(Command.Alarm(6, 15), "me acorde às 6:15")
        check(Command.Alarm(8, 0), "coloque um despertador para 8 horas")
        check(Command.Timer(300), "timer de 5 minutos")
        check(Command.Volume(false), "diminua o volume")
        check(Command.Route("avenida paulista"), "como chegar na Avenida Paulista")
        check(Command.Search("marketing digital"), "pesquise sobre marketing digital")
        check(Command.Dial("11999990000"), "ligue para 11 99999-0000")
        check(Command.Camera, "abrir a câmera")
        check(Command.OpenApp("whatsapp"), "abre o zap")
        check(Command.Date, "que dia é hoje?")
        check(Command.Help, "Zen, o que você pode fazer?")
        check(Command.Site("zentrix.com.br"), "abra o site zentrix.com.br")
    }

    @Test
    fun conversaNaoViraComando() {
        listOf(
            "como economizar bateria?",
            "o que é uma lanterna",
            "quero abrir uma empresa de tecnologia",
            "abra uma discussão sobre o nosso plano de vendas",
            "me acorde às 25",
            "oi",
        ).forEach { assertNull(it, Command.parse(it)) }
    }
}
