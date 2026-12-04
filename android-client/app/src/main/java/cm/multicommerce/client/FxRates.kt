package cm.multicommerce.client

import android.content.Context
import androidx.work.*
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.MathContext
import java.net.URL
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection

/** Public reference data only. No customer, supplier or transaction is transmitted. */
object FxRates {
    private fun prefs(context: Context)=context.getSharedPreferences("fx_reference_v1",Context.MODE_PRIVATE)
    fun automatic(context: Context)=prefs(context).getBoolean("automatic",true)
    fun setAutomatic(context: Context,value: Boolean) {prefs(context).edit().putBoolean("automatic",value).apply();schedule(context)}
    fun status(context: Context)=prefs(context).getString("status","Aucun taux téléchargé").orEmpty()
    fun schedule(context: Context) {
        val manager=WorkManager.getInstance(context)
        if(!automatic(context)){manager.cancelUniqueWork("boutik-fx-daily");return}
        val request=PeriodicWorkRequestBuilder<FxRefreshWorker>(24,TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
        manager.enqueueUniquePeriodicWork("boutik-fx-daily",ExistingPeriodicWorkPolicy.KEEP,request)
    }
    @Synchronized fun refresh(context: Context,force: Boolean=false) {
        val p=prefs(context);val now=System.currentTimeMillis()
        if(!force && now-p.getLong("fetched",0)<TimeUnit.HOURS.toMillis(24))return
        val connection=URL("https://api.frankfurter.dev/v2/rates?base=EUR").openConnection() as HttpsURLConnection
        connection.connectTimeout=12000;connection.readTimeout=12000;connection.instanceFollowRedirects=false
        try {
            require(connection.responseCode==200){"Service de change indisponible"}
            val bytes=connection.inputStream.use {input ->
                val output=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192)
                while(true){val n=input.read(buffer);if(n<0)break;require(output.size()+n<=1000000);output.write(buffer,0,n)}
                output.toByteArray()
            }
            val rows=JSONArray(String(bytes,Charsets.UTF_8));require(rows.length() in 1..500)
            val rates=JSONObject().put("EUR",JSONObject().put("rate","1").put("date",LocalDate.now().toString()))
            for(i in 0 until rows.length()) {
                val row=rows.getJSONObject(i);require(row.getString("base")=="EUR")
                val quote=FxQuote("EUR",row.getString("quote"),row.get("rate").toString(),row.getString("date"),"Frankfurter v2").checked()
                rates.put(quote.target,JSONObject().put("rate",quote.rate).put("date",quote.date))
            }
            require(rates.has("XAF")){"Le flux ne contient pas XAF"}
            p.edit().putString("rates",rates.toString()).putLong("fetched",now)
                .putString("status","Dernier téléchargement : "+java.time.Instant.ofEpochMilli(now)).commit()
        } finally {connection.disconnect()}
    }
    fun manual(context: Context,scope: String,source: String,target: String): FxQuote? = runCatching {
        val row=JSONObject(prefs(context).getString("manual:$scope:$source:$target",null) ?: return@runCatching null)
        FxQuote(source,target,row.getString("rate"),row.getString("date"),"Manuel propriétaire").checked()
    }.getOrNull()
    fun preferred(context: Context,scope: String,source: String,target: String): FxQuote? {
        if(source==target)return FxQuote(source,target,"1",LocalDate.now().toString(),"Même monnaie")
        if(automatic(context))return quote(context,source,target)
        manual(context,scope,source,target)?.let {return it}
        manual(context,scope,target,source)?.let {reverse ->
            return FxQuote(source,target,BigDecimal.ONE.divide(BigDecimal(reverse.rate),18,java.math.RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString(),reverse.date,reverse.provider+" · inverse").checked()
        }
        return null
    }
    fun saveManual(context: Context,scope: String,quote: FxQuote) {
        quote.checked();prefs(context).edit().putString("manual:$scope:${quote.source}:${quote.target}",JSONObject().put("rate",quote.rate).put("date",quote.date).toString()).commit()
    }
    fun listManual(context: Context,scope: String,target: String): List<FxQuote> {
        val prefix="manual:$scope:"
        return prefs(context).all.entries.mapNotNull {(key,value) ->
            if(!key.startsWith(prefix))null else {
                val parts=key.removePrefix(prefix).split(":")
                if(parts.size!=2 || parts[1]!=target)null else runCatching {
                    val row=JSONObject(value as? String ?: return@runCatching null)
                    FxQuote(parts[0],target,row.getString("rate"),row.getString("date"),"Manuel propriétaire").checked()
                }.getOrNull()
            }
        }.sortedBy {it.source}
    }
    fun deleteManual(context: Context,scope: String,source: String,target: String) {
        prefs(context).edit().remove("manual:$scope:$source:$target").commit()
    }
    fun quote(context: Context,source: String,target: String): FxQuote? {
        if(source==target)return FxQuote(source,target,"1",LocalDate.now().toString(),"Même monnaie")
        return runCatching {
            val rates=JSONObject(prefs(context).getString("rates","{}").orEmpty())
            val from=rates.getJSONObject(source);val to=rates.getJSONObject(target)
            val date=minOf(from.getString("date"),to.getString("date"))
            FxQuote(source,target,BigDecimal(to.getString("rate")).divide(BigDecimal(from.getString("rate")),MathContext.DECIMAL128)
                .setScale(12,java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString(),date,"Frankfurter v2").checked()
        }.getOrNull()
    }
}
class FxRefreshWorker(context: Context,params: WorkerParameters): Worker(context,params) {
    override fun doWork(): Result {
        if(!FxRates.automatic(applicationContext))return Result.success()
        return try {FxRates.refresh(applicationContext);Result.success()}catch(e: Exception){Result.retry()}
    }
}
