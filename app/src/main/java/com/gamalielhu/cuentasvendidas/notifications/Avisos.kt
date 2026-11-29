package com.gamalielhu.cuentasvendidas.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.gamalielhu.cuentasvendidas.MainActivity
import com.gamalielhu.cuentasvendidas.R
import com.gamalielhu.cuentasvendidas.data.AccountRecord
import com.gamalielhu.cuentasvendidas.data.Fechas
import com.gamalielhu.cuentasvendidas.data.Vencimientos
import com.gamalielhu.cuentasvendidas.data.servicioVisible

object Avisos {
    private const val CANAL = "vencimientos"

    fun crearCanal(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CANAL, "Vencimientos", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Aviso un día antes y el mismo día en que vence una cuenta (cliente o proveedor)"
            }
        )
    }

    fun permitido(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** @param proveedor true = vence la cuenta real (renovar); false = vence la venta al cliente. */
    @SuppressLint("MissingPermission")
    fun avisar(ctx: Context, r: AccountRecord, proveedor: Boolean, dias: Long) {
        if (!permitido(ctx)) return
        val cuando = if (dias <= 0) "vence HOY" else "vence mañana"
        val servicio = r.servicioVisible()
        val fecha = Fechas.formato(if (proveedor) r.supplierExpiryDate else r.clientExpiryDate).orEmpty()
        val titulo = if (proveedor) "$servicio: proveedor $cuando, renovar"
        else "$servicio: cliente $cuando"
        val texto = buildString {
            if (proveedor) {
                append("Vence proveedor $fecha · ${r.accountEmailOrUser}")
                if (r.cardUsed.isNotBlank()) append("\nTarjeta: ${r.cardUsed}")
                if (r.supplierName.isNotBlank()) append("\nProveedor: ${r.supplierName}")
            } else {
                append("Avisar a ${r.clientName.ifBlank { r.clientPhone.ifBlank { "cliente" } }} · vence $fecha")
                append("\nCuenta: ${r.accountEmailOrUser}")
                if (r.clientPhone.isNotBlank()) append(" · ${r.clientPhone}")
            }
        }
        val abrir = PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val b = NotificationCompat.Builder(ctx, CANAL)
            .setSmallIcon(R.drawable.ic_aviso)
            .setContentTitle(titulo)
            .setContentText(texto.substringBefore('\n'))
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setContentIntent(abrir)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
        if (!proveedor && WhatsApp.tieneNumero(r)) {
            val wa = PendingIntent.getActivity(
                ctx, r.id.toInt(), WhatsApp.intent(ctx, r),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            b.addAction(0, "Enviar WhatsApp", wa)
        }
        try {
            NotificationManagerCompat.from(ctx).notify((r.id * 4 + (if (proveedor) 1 else 0) + (if (dias <= 0) 2 else 0)).toInt(), b.build())
        } catch (_: SecurityException) {
        }
    }
}

object WhatsApp {
    /** 8 dígitos 6/7 = Bolivia (+591); 9 dígitos con 9 = Perú (+51); si ya trae código, tal cual. */
    private fun numero(tel: String): String {
        val d = tel.filter(Char::isDigit)
        return when {
            d.length == 8 && (d[0] == '6' || d[0] == '7') -> "591$d"
            d.length == 9 && d[0] == '9' -> "51$d"
            else -> d
        }
    }

    fun tieneNumero(r: AccountRecord) = r.clientPhone.count(Char::isDigit) >= 7

    /** Mensaje según cuántos días faltan para el vencimiento del cliente (contados el día que se envía). */
    fun mensaje(r: AccountRecord, hoy: Long = Vencimientos.hoy()): String {
        val f = r.clientExpiryDate
        val fecha = Fechas.formato(f)
        val nombre = r.clientName.substringBefore(' ').trim()
        val servicio = r.servicioVisible().let { if (it == "Cuenta") "streaming" else it }
        val correo = r.accountEmailOrUser.trim()
        val cuenta = "tu cuenta de *$servicio*" + if (correo.isNotEmpty()) " ($correo)" else ""
        val d = f?.let { it - hoy }
        return buildString {
            append(if (nombre.isNotEmpty()) "Hola $nombre, " else "Hola, ")
            when {
                d == null -> append("$cuenta está por vencer. Se cortará el acceso a ese correo si no renuevas.")
                d < 0 -> append("$cuenta venció el $fecha. El acceso a ese correo se cortará si no renuevas.")
                d == 0L -> append("$cuenta *venció hoy* ($fecha). El acceso a ese correo se cortará hoy si no renuevas.")
                d == 1L -> append("$cuenta *vence mañana* ($fecha). Mañana se cortará el acceso a ese correo si no renuevas.")
                else -> append("$cuenta vence el $fecha (en $d días). Ese día se cortará el acceso a ese correo si no renuevas.")
            }
            append("\n¿Deseas renovarla? Envíame la captura del pago. ¡Gracias!")
        }
    }

    private const val BUSINESS = "com.whatsapp.w4b"
    private const val NORMAL = "com.whatsapp"

    private fun instalada(ctx: Context, paquete: String) = try {
        ctx.packageManager.getPackageInfo(paquete, 0); true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    /** WhatsApp Business primero; si no está, WhatsApp normal; si no, el enlace. */
    fun intent(ctx: Context, r: AccountRecord): Intent {
        val i = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://api.whatsapp.com/send?phone=${numero(r.clientPhone)}&text=${Uri.encode(mensaje(r))}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        when {
            instalada(ctx, BUSINESS) -> i.setPackage(BUSINESS)
            instalada(ctx, NORMAL) -> i.setPackage(NORMAL)
        }
        return i
    }

    fun abrir(ctx: Context, r: AccountRecord) {
        try {
            ctx.startActivity(intent(ctx, r))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(ctx, "No se encontró WhatsApp Business", Toast.LENGTH_SHORT).show()
        }
    }
}
