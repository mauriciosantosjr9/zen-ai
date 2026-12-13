package br.com.zentrix.zen

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Executa um comando e devolve uma frase dizendo o que realmente aconteceu. */
class Phone(private val context: Context) {

    fun run(command: Command): String = try {
        execute(command)
    } catch (e: Exception) {
        "Não consegui fazer isso neste aparelho."
    }

    private fun execute(command: Command): String = when (command) {
        is Command.Torch -> torch(command.on)
        Command.Battery -> {
            val level = context.getSystemService(BatteryManager::class.java)
                .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            "A bateria está em $level por cento."
        }
        Command.Time -> "Agora são ${LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))}."
        Command.Date -> "Hoje é " + LocalDate.now().format(
            DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' yyyy", Locale("pt", "BR"))
        ) + "."
        Command.Help -> "Posso abrir aplicativos e sites, ligar a lanterna, dizer bateria, hora e data, " +
            "criar alarme e temporizador, ajustar o volume, traçar rota, pesquisar e preparar ligações."
        is Command.Alarm -> {
            open(
                Intent(AlarmClock.ACTION_SET_ALARM)
                    .putExtra(AlarmClock.EXTRA_HOUR, command.hour)
                    .putExtra(AlarmClock.EXTRA_MINUTES, command.minute)
            )
            "Abri o relógio com o alarme para %02d:%02d. Confira se ficou ativo.".format(command.hour, command.minute)
        }
        is Command.Timer -> {
            open(Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, command.seconds))
            "Abri o temporizador. Confira se começou."
        }
        is Command.Volume -> {
            context.getSystemService(AudioManager::class.java).adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                if (command.up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
                AudioManager.FLAG_SHOW_UI,
            )
            if (command.up) "Aumentei o volume." else "Abaixei o volume."
        }
        is Command.Route -> {
            view("geo:0,0?q=${Uri.encode(command.place)}")
            "Abrindo o mapa para ${command.place}."
        }
        is Command.Search -> {
            view("https://www.google.com/search?q=${Uri.encode(command.query)}")
            "Pesquisando ${command.query}."
        }
        is Command.Dial -> {
            open(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(command.number)}")))
            "Deixei o número no discador. Toque em ligar para confirmar."
        }
        is Command.Site -> {
            view("https://${command.address}")
            "Abrindo ${command.address}."
        }
        Command.Camera -> {
            open(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
            "Abrindo a câmera."
        }
        Command.Settings -> {
            open(Intent(Settings.ACTION_SETTINGS))
            "Abrindo as configurações."
        }
        is Command.OpenApp -> openApp(command.name)
    }

    private fun torch(on: Boolean): String {
        val cameras = context.getSystemService(CameraManager::class.java)
        val id = cameras.cameraIdList.firstOrNull {
            cameras.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return "Este aparelho não tem lanterna."
        cameras.setTorchMode(id, on)
        return if (on) "Lanterna ligada." else "Lanterna desligada."
    }

    private fun openApp(name: String): String {
        val manager = context.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = manager.queryIntentActivities(launcher, 0).map {
            Command.normalize(it.loadLabel(manager).toString()) to it.activityInfo.packageName
        }
        val match = apps.firstOrNull { it.first == name }
            ?: apps.filter { it.first.startsWith(name) }.minByOrNull { it.first.length }
            ?: return "Não encontrei um aplicativo chamado $name."
        val intent = manager.getLaunchIntentForPackage(match.second)
            ?: return "Não consegui abrir $name."
        open(intent)
        return "Abrindo $name."
    }

    private fun view(address: String) = open(Intent(Intent.ACTION_VIEW, Uri.parse(address)))

    private fun open(intent: Intent) = context.startActivity(intent)
}
