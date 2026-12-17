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
import androidx.core.view.WindowCompat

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
        if(packageName!="dev.paisa.qa")window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        locked=data.secure()
        quick=intent.getStringExtra("type")
        setContent{
            val b by data.book.collectAsState()
            val err by data.error.collectAsState()
            val s=b?.s?:Settings()
            val dark=when(s.dark){"Dark"->true;"Light"->false;else->isSystemInDarkTheme()}
            SideEffect {
                val bars=WindowCompat.getInsetsController(window,window.decorView)
                bars.isAppearanceLightStatusBars = !dark
                bars.isAppearanceLightNavigationBars = !dark
            }
            PaisaTheme(dark,s.accent){
                Surface(Modifier.fillMaxSize(),color=scheme.background){
                    if(b!=null) Dashboard(b!!,quick){quick=null}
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
    @Composable fun Lock(unlock:()->Unit){UnlockScreen(this){if(active)unlock()}}
}
@Composable fun Dashboard(b:Book,quick:String?,consume:()->Unit){
    var tab by remember{mutableIntStateOf(0)}
    var page by remember{mutableStateOf("")}
    var draft by remember{mutableStateOf<Tx?>(null)}
    var account by remember{mutableStateOf("")}
    val last=remember(b){b.timeline.sorted.firstOrNull{it.type=="Expense" && b.s.accounts.any{a->a.name==it.account&&!a.hidden}}}
    fun fresh(type:String="Expense")=Tx(type=type,account=last?.account?:b.s.accounts.firstOrNull{!it.hidden}?.name?:"",category=if(type=="Income")"Salary" else last?.category?:"Food")
    LaunchedEffect(quick){if(quick in types){draft=fresh(quick!!);consume()}}
    val back={page="";Unit}
    val d=draft
    when{
        d!=null->key(d.id){Editor(b,d,{draft=null},{draft=it})}
        page=="Account"->AccountForm(b,account,back)
        page=="PC Manager"->Desktop(back)
        page!=""&&page!="PC Manager"->Tools(b,page,back){draft=it}
        else->{
            BackHandler(tab!=0){tab=0}
            Scaffold(containerColor=scheme.background,bottomBar={
                NavigationBar(containerColor=if(scheme.background==Color.Black) Color.Black else scheme.surface,tonalElevation=0.dp){
                    tabs.forEachIndexed{i,t->NavigationBarItem(selected=tab==i,onClick={tab=i},
                        icon={Icon(icons[i],t)},label={Text(t,fontSize=12.sp,maxLines=1,fontWeight=if(tab==i)FontWeight.Bold else FontWeight.Medium)},
                        colors=NavigationBarItemDefaults.colors(
                            selectedIconColor=scheme.onPrimary,selectedTextColor=scheme.onSurface,
                            indicatorColor=scheme.primary,unselectedIconColor=scheme.onSurfaceVariant,unselectedTextColor=scheme.onSurfaceVariant))}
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
                        else->More(b){page=it}
                    }
                }
            }
        }
    }
}
