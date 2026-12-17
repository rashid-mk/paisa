package dev.paisa
import android.content.*
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.platform.LocalContext
import java.time.*
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.*
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.security.keystore.*
import java.net.Inet4Address
import java.security.*
import java.security.spec.ECGenParameterSpec
import javax.net.ssl.*
import fi.iki.elonen.NanoHTTPD

fun Paisa.lan():String {
    val cm=getSystemService(ConnectivityManager::class.java)
    val n=cm.activeNetwork
    require(cm.getNetworkCapabilities(n)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)==true){"Connect to local Wi-Fi first"}
    return cm.getLinkProperties(n)?.linkAddresses?.map{it.address}?.firstOrNull{it is Inet4Address&&it.isSiteLocalAddress}?.hostAddress?:error("Private IPv4 address required")
}
// Keystore authorizations are immutable. Rotate only the server key on upgrade.
// Conscrypt signs an already hashed TLS transcript with NONEwithECDSA.
private const val TLS_ALIAS = "paisa-tls-v2"
fun tls():Pair<SSLServerSocketFactory,String>{
    val store=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
    if(!store.containsAlias(TLS_ALIAS)){
        KeyPairGenerator.getInstance("EC","AndroidKeyStore").apply{
            initialize(KeyGenParameterSpec.Builder(TLS_ALIAS,KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
                .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                .setDigests(KeyProperties.DIGEST_NONE,KeyProperties.DIGEST_SHA256,KeyProperties.DIGEST_SHA384,KeyProperties.DIGEST_SHA512).build())
            generateKeyPair()
        }
    }
    val cert=store.getCertificate(TLS_ALIAS) as java.security.cert.X509Certificate
    val key=store.getKey(TLS_ALIAS,null) as PrivateKey
    val km=object:X509ExtendedKeyManager(){
        override fun getCertificateChain(alias:String)=arrayOf(cert)
        override fun getPrivateKey(alias:String)=key
        override fun getServerAliases(type:String?,issuers:Array<out Principal>?)=if(type=="EC")arrayOf(TLS_ALIAS)else null
        override fun chooseServerAlias(type:String?,issuers:Array<out Principal>?,socket:java.net.Socket?)=if(type=="EC")TLS_ALIAS else null
        override fun chooseEngineServerAlias(type:String?,issuers:Array<out Principal>?,engine:SSLEngine?)=if(type=="EC")TLS_ALIAS else null
        override fun getClientAliases(type:String?,issuers:Array<out Principal>?)=null
        override fun chooseClientAlias(types:Array<out String>?,issuers:Array<out Principal>?,socket:java.net.Socket?)=null
    }
    val ctx=SSLContext.getInstance("TLS").apply{init(arrayOf(km),null,SecureRandom())}
    return ctx.serverSocketFactory to MessageDigest.getInstance("SHA-256").digest(cert.encoded).joinToString(":"){"%02X".format(it)}
}
class Server(val data:Paisa,val ip:String):NanoHTTPD(ip,8443){
    val url="https://$ip:8443"
    val code=(SecureRandom().nextInt(90000000)+10000000).toString()
    val fingerprint:String
    private val token=random(32).encode()
    private var failures=0
    private var paired=false
    private var snapshot:Book?=null
    private var revision=0
    private val deadline=android.os.SystemClock.elapsedRealtime()+900000
    @Volatile var closed=false
    init{
        val (factory,fp)=tls()
        fingerprint=fp
        makeSecure(factory,arrayOf("TLSv1.2"))
    }
    fun valid()=!closed&&android.os.SystemClock.elapsedRealtime()<deadline
    private fun reply(body:String="",status:Response.Status=Response.Status.OK,mime:String="application/json")=
        newFixedLengthResponse(status,mime,body).apply{
            addHeader("Cache-Control","no-store")
            addHeader("Content-Security-Policy","default-src 'self'; frame-ancestors 'none'; base-uri 'none'; object-src 'none'; style-src 'self' 'unsafe-inline'")
            addHeader("X-Content-Type-Options","nosniff")
        }
    @Synchronized override fun serve(session:IHTTPSession):Response{
        fun denied()=reply("Denied",Response.Status.FORBIDDEN,"text/plain")
        val h=session.headers
        if(!valid()||h["host"]!="$ip:8443"||h["origin"]?.let{it!=url}==true)return denied()
        val path=session.uri
        if(session.method==Method.GET&&path in listOf("/","/app.js","/style.css")){
            val file=if(path=="/")"index.html" else path.drop(1)
            return reply(data.assets.open(file).bufferedReader().use{it.readText()},mime=when(file){"index.html"->"text/html; charset=utf-8";"app.js"->"text/javascript";else->"text/css"})
        }
        if(session.method!=Method.POST||h["origin"]!=url)return denied()
        if(path=="/pair"){
            if(paired||failures>=5||h["x-code"]!=code){failures++;return denied()}
            paired=true
            return reply(json.toJson(token))
        }
        if(!paired||h["authorization"]!="Bearer $token")return denied()
        return try{
            if(path=="/xlsx"){
                val bytes=java.io.ByteArrayOutputStream()
                data.book.value!!.xlsx(bytes)
                return newFixedLengthResponse(Response.Status.OK,"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",bytes.toByteArray().inputStream(),bytes.size().toLong()).apply{addHeader("Cache-Control","no-store")}
            }
            if(path=="/csv")return reply(data.book.value!!.csv(),mime="text/csv")
            if(path=="/change"){
                val length=h["content-length"]?.toIntOrNull()?:return denied()
                require(length in 1..262144)
                val bytes=ByteArray(length)
                java.io.DataInputStream(session.inputStream).readFully(bytes)
                val c=json.fromJson(String(bytes),Change::class.java)
                data.update{b->
                    require(valid()&&snapshot===b&&revision==c.version){"Reload before editing"}
                    val rows=if(c.entry!=null){
                        val t=c.entry
                        val old=b.rows.firstOrNull{it.id==t.id}
                        require(old!=null||t.id=="")
                        require(t.receipt==(old?.receipt?:""))
                        listOf(if(old==null)t.copy(id=uid())else t)+b.rows.filterNot{it.id==t.id}
                    }else b.rows.filterNot{it.id in c.delete}
                    b.copy(rows=rows)
                }
            }else require(path=="/book")
            val current=data.book.value!!
            if(snapshot!==current)revision++
            snapshot=current
            reply(json.toJson(mapOf("version" to revision,"accounts" to current.balances().mapValues{raw(it.value)},"cats" to current.s.cats.map{it.name},
                "rows" to current.rows.map{mapOf("tx" to it,"price" to raw(it.amount),"cost" to raw(it.fee))})))
        }catch(_:Exception){reply("Invalid or stale entry",Response.Status.CONFLICT,"text/plain")}
    }
    data class Change(val version:Int,val entry:Tx?,val delete:Set<String>)
}
@Composable fun Desktop(back:()->Unit){
    val a=app
    var server by remember{mutableStateOf<Server?>(null)}
    var running by remember{mutableStateOf(false)}
    LaunchedEffect(running){
        if(running){
            var created:Server?=null
            try{
                withContext(Dispatchers.IO){created=Server(a,a.lan()).also{it.start(8000,true)}}
                server=created
                while(created?.valid()==true)delay(1000)
            }catch(e:Exception){if(e !is CancellationException)a.error.value=e.message?:"Unable to start"}
            finally{
                created?.closed=true
                server=null
                withContext(NonCancellable+Dispatchers.IO){created?.stop()}
                running=false
            }
        }
    }
    val view=androidx.compose.ui.platform.LocalView.current
    DisposableEffect(running){view.keepScreenOn=running;onDispose{view.keepScreenOn=false}}
    Page("PC Manager",back){
        Panel{
            Row(verticalAlignment=Alignment.CenterVertically){
                Box(Modifier.size(54.dp).background(scheme.primaryContainer,CircleShape),contentAlignment=Alignment.Center){
                    Icon(Icons.Rounded.Computer,null,tint=scheme.onPrimaryContainer)
                }
                Column(Modifier.padding(start=14.dp)){
                    Text("Edit on your computer",style=MaterialTheme.typography.titleMedium)
                    Hint("Private session on this Wi-Fi network")
                }
            }
            Hint("Use a trusted Wi-Fi network. Keep this screen open so the phone does not sleep. The session ends after 15 minutes or when you tap Stop session.")
        }
        server?.let{srv->
            Panel{
                SectionLabel("Open this address in your browser")
                Surface(shape=RoundedCornerShape(16.dp),color=scheme.primaryContainer,modifier=Modifier.fillMaxWidth()){
                    Text(srv.url,Modifier.padding(horizontal=14.dp,vertical=12.dp),fontWeight=FontWeight.Bold,fontSize=17.sp,color=scheme.onPrimaryContainer)
                }
                SectionLabel("Single-use pairing code")
                Text(srv.code,fontSize=32.sp,fontWeight=FontWeight.Bold,letterSpacing=4.sp,color=scheme.primary)
                HorizontalDivider(color=scheme.outlineVariant.copy(alpha=.5f))
                SectionLabel("Steps")
                Hint("1. Open the full address on your PC. Type https:// at the start.")
                Hint("2. If the browser shows a privacy warning, open Advanced and choose Proceed. You can check the certificate fingerprint below.")
                Hint("3. Enter the pairing code above.")
                SectionLabel("Certificate SHA-256 fingerprint")
                Hint("Compare this fingerprint if your browser shows it.")
                Text(srv.fingerprint,fontSize=11.sp,lineHeight=16.sp,fontFamily=androidx.compose.ui.text.font.FontFamily.Monospace,color=scheme.onSurfaceVariant)
            }
        }
        if(running&&server==null)Hint("Starting secure session…")
        Button({running=!running},Modifier.fillMaxWidth().height(52.dp),shape=RoundedCornerShape(18.dp),
            colors=ButtonDefaults.buttonColors(containerColor=if(running)scheme.error else scheme.primary,contentColor=if(running)scheme.onError else scheme.onPrimary)){
            Icon(if(running)Icons.Rounded.Close else Icons.Rounded.Computer,null,Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(if(running)"Stop session" else "Start PC Manager")
        }
    }
}
