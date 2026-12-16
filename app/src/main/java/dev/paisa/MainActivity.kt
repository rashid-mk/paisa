package dev.paisa
import android.content.*
import androidx.activity.*
import androidx.activity.compose.*
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import java.time.*
import kotlinx.coroutines.*
import android.hardware.biometrics.BiometricPrompt
import android.os.*
import androidx.activity.ComponentActivity
import android.view.WindowManager

fun Paisa.secure()= !prefs.getString("pin","").isNullOrEmpty()

class MainActivity:ComponentActivity(){
    private val data get()=application as Paisa
    private var locked by mutableStateOf(false)
    private var quick by mutableStateOf<String?>(null)
    private var active by mutableStateOf(true)
    override fun onNewIntent(intent:Intent){super.onNewIntent(intent);quick=intent.getStringExtra("type")}
    override fun onStop(){active=false;locked=data.secure();super.onStop()}
    override fun onStart(){super.onStart();active=true;data.launch{data.update{it.advance()}}}
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        locked=data.secure()
        quick=intent.getStringExtra("type")
        setContent{
            val b by data.book.collectAsState()
            val err by data.error.collectAsState()
            val s=b?.s?:Settings()
            val dark=when(s.dark){"Dark"->true;"Light"->false;else->isSystemInDarkTheme()}
            PaisaTheme(dark,s.accent){
                Surface(Modifier.fillMaxSize(),color=scheme.background){
                    if(b!=null) Dashboard(b!!,quick,active&&!locked){quick=null}
                    else Box(contentAlignment=Alignment.Center){CircularProgressIndicator()}
                    if(locked) androidx.compose.ui.window.Dialog(
                        onDismissRequest={finish()},
                        properties=androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth=false,securePolicy=androidx.compose.ui.window.SecureFlagPolicy.SecureOn)
                    ){Surface(Modifier.fillMaxSize(),color=scheme.background){Lock{locked=false}}}
                    if(!locked && err.isNotEmpty()) AlertDialog(onDismissRequest={data.error.value=""},shape=round,containerColor=scheme.surface,
                        title={Text("Paisa")},text={Text(err)},confirmButton={TextButton({data.error.value=""}){Text("OK")}})
                }
            }
        }
    }
    @Composable fun Lock(unlock:()->Unit){
        var value by remember{mutableStateOf("")}
        var msg by remember{mutableStateOf("")}
        var busy by remember{mutableStateOf(false)}
        val scope=rememberCoroutineScope()
        val bio=data.prefs.getBoolean("bio",false)
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(28.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
            Surface(shape=RoundedCornerShape(26.dp),color=scheme.primaryContainer,modifier=Modifier.size(76.dp)){
                Box(contentAlignment=Alignment.Center){Icon(Icons.Rounded.Lock,null,Modifier.size(34.dp),tint=scheme.onPrimaryContainer)}
            }
            Spacer(Modifier.height(18.dp))
            Text("Paisa",style=MaterialTheme.typography.headlineMedium)
            Hint("Enter your PIN to unlock")
            Spacer(Modifier.height(24.dp))
            Field("Enter PIN",value,true,true){value=it}
            Text(msg,color=scheme.error)
            Spacer(Modifier.height(8.dp))
            Button(enabled=!busy,modifier=Modifier.fillMaxWidth().height(52.dp),shape=RoundedCornerShape(18.dp),onClick={
                if(data.prefs.getLong("retry",0)>System.currentTimeMillis())msg="Wait before trying again"
                else scope.launch{
                    busy=true
                    val ok=withContext(Dispatchers.IO){data.verify(value)}
                    busy=false
                    data.prefs.edit().putLong("retry",if(ok)0 else System.currentTimeMillis()+5000).apply()
                    if(ok)unlock() else {msg="Incorrect PIN";value=""}
                }
            }){Text("Unlock")}
            if(bio) TextButton({
                BiometricPrompt.Builder(this@MainActivity).setTitle("Unlock Paisa")
                    .setNegativeButton("Cancel",mainExecutor){_,_->}.build()
                    .authenticate(CancellationSignal(),mainExecutor,object:BiometricPrompt.AuthenticationCallback(){
                        override fun onAuthenticationSucceeded(result:BiometricPrompt.AuthenticationResult){if(active)unlock()}
                        override fun onAuthenticationError(code:Int,error:CharSequence){msg=error.toString()}
                    })
            }){
                Icon(Icons.Rounded.Fingerprint,null,Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Use biometrics")
            }
        }
    }
}
@Composable fun Dashboard(b:Book,quick:String?,active:Boolean,consume:()->Unit){
    var tab by remember{mutableIntStateOf(0)}
    var page by remember{mutableStateOf("")}
    var draft by remember{mutableStateOf<Tx?>(null)}
    var account by remember{mutableStateOf("")}
    val last=b.rows.firstOrNull{it.type=="Expense" && b.s.accounts.any{a->a.name==it.account&&!a.hidden}}
    fun fresh(type:String="Expense")=Tx(type=type,account=last?.account?:b.s.accounts.firstOrNull{!it.hidden}?.name?:"",category=if(type=="Income")"Salary" else last?.category?:"Food")
    LaunchedEffect(quick){if(quick in types){draft=fresh(quick!!);consume()}}
    LaunchedEffect(active){if(!active&&page=="PC Manager")page=""}
    val back={page="";Unit}
    val d=draft
    when{
        d!=null->key(d.id){Editor(b,d,{draft=null},{draft=it})}
        page=="Account"->AccountForm(b,account,back)
        page=="PC Manager"&&active->Desktop(back)
        page!=""&&page!="PC Manager"->Tools(b,page,back){draft=it}
        else->{
            BackHandler(tab!=0){tab=0}
            Scaffold(containerColor=scheme.background,bottomBar={
                NavigationBar(containerColor=scheme.surface,tonalElevation=0.dp){
                    tabs.forEachIndexed{i,t->NavigationBarItem(selected=tab==i,onClick={tab=i},
                        icon={Icon(icons[i],t)},label={Text(t,fontSize=11.sp,maxLines=1)},
                        colors=NavigationBarItemDefaults.colors(
                            selectedIconColor=scheme.onPrimaryContainer,selectedTextColor=scheme.onSurface,
                            indicatorColor=scheme.primaryContainer,unselectedIconColor=scheme.onSurfaceVariant,unselectedTextColor=scheme.onSurfaceVariant))}
                }
            },floatingActionButton={
                if(tab==0||tab==2)FloatingActionButton({if(tab==2){account="";page="Account"}else draft=fresh()},
                    modifier=Modifier.size(62.dp),shape=RoundedCornerShape(22.dp),
                    containerColor=scheme.primary,contentColor=scheme.onPrimary,
                    elevation=FloatingActionButtonDefaults.elevation(defaultElevation=3.dp, pressedElevation=6.dp)){
                    Icon(Icons.Rounded.Add,"Add",Modifier.size(30.dp))
                }
            }){pad->
                Box(Modifier.padding(pad).padding(horizontal=16.dp)){
                    when(tab){
                        0,1->key(tab){Journal(b,tab==1){draft=it}}
                        2->Accounts(b,{account=it;page="Account"},{draft=it})
                        else->More{page=it}
                    }
                }
            }
        }
    }
}
