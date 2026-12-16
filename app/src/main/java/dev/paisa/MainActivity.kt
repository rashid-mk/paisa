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
import android.hardware.biometrics.BiometricPrompt
import android.os.*
import androidx.activity.ComponentActivity
import android.view.WindowManager

val scheme @Composable get()=MaterialTheme.colorScheme
val ink=Color(0xff103e38)
val lime=Color(0xffcdf59a)
val rose=Color(0xffcf505c)
val round=RoundedCornerShape(20.dp)
val app @Composable get()=LocalContext.current.applicationContext as Paisa
val modes=listOf("Daily","Calendar","Weekly","Monthly","Total")
val tabs=listOf("Transactions","Stats","Accounts","More")
val icons=listOf(Icons.Rounded.ReceiptLong,Icons.Rounded.DonutLarge,Icons.Rounded.AccountBalanceWallet,Icons.Rounded.GridView)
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
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        locked=data.secure()
        quick=intent.getStringExtra("type")
        setContent{
            val b by data.book.collectAsState()
            val err by data.error.collectAsState()
            val s=b?.s?:Settings()
            val dark=when(s.dark){"Dark"->true;"Light"->false;else->isSystemInDarkTheme()}
            val accent=when(s.accent){"Blue"->Color(0xff305ba6);"Plum"->Color(0xff89427a);else->Color(0xff006b56)}
            MaterialTheme(colorScheme=if(dark)darkColorScheme(primary=Color(0xff98e2c2),background=Color(0xff101816),surface=Color(0xff192420))
                else lightColorScheme(primary=accent,background=Color(0xfff4f6f3),surface=Color.White,onSurface=Color(0xff182923),
                    primaryContainer=Color(0xffdbf3e7),secondaryContainer=Color(0xffd5f4de),onSecondaryContainer=ink)){
                Surface(Modifier.fillMaxSize(),color=scheme.background){
                    if(b!=null) Dashboard(b!!,quick,active&&!locked){quick=null}
                    else Box(contentAlignment=Alignment.Center){CircularProgressIndicator()}
                    if(locked) androidx.compose.ui.window.Dialog(
                        onDismissRequest={finish()},
                        properties=androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth=false,securePolicy=androidx.compose.ui.window.SecureFlagPolicy.SecureOn)
                    ){Surface(Modifier.fillMaxSize()){Lock{locked=false}}}
                    if(!locked && err.isNotEmpty()) AlertDialog(onDismissRequest={data.error.value=""},title={Text("Paisa")},text={Text(err)},confirmButton={TextButton({data.error.value=""}){Text("OK")}})
                }
            }
        }
    }
    @Composable fun Lock(unlock:()->Unit){
        var value by remember{mutableStateOf("")}
        var msg by remember{mutableStateOf("")}
        var busy by remember{mutableStateOf(false)}
        val scope=rememberCoroutineScope()
        Column(Modifier.systemBarsPadding().padding(28.dp),verticalArrangement=Arrangement.Center){
            Heading("Paisa")
            Spacer(Modifier.height(20.dp))
            Field("Enter PIN",value,true,true){value=it}
            Text(msg,color=scheme.error)
            Button(enabled=!busy,onClick={
                if(data.prefs.getLong("retry",0)>System.currentTimeMillis())msg="Wait before trying again"
                else scope.launch{
                    busy=true
                    val ok=withContext(Dispatchers.IO){data.verify(value)}
                    busy=false
                    data.prefs.edit().putLong("retry",if(ok)0 else System.currentTimeMillis()+5000).apply()
                    if(ok)unlock() else {msg="Incorrect PIN";value=""}
                }
            }){Text("Unlock")}
            if(data.prefs.getBoolean("bio",false)) TextButton({
                BiometricPrompt.Builder(this@MainActivity).setTitle("Unlock Paisa")
                    .setNegativeButton("Cancel",mainExecutor){_,_->}.build()
                    .authenticate(CancellationSignal(),mainExecutor,object:BiometricPrompt.AuthenticationCallback(){
                        override fun onAuthenticationSucceeded(result:BiometricPrompt.AuthenticationResult){if(active)unlock()}
                        override fun onAuthenticationError(code:Int,error:CharSequence){msg=error.toString()}
                    })
            }){Text("Use biometrics")}
        }
    }
}
@Composable fun Heading(name:String){Text(name,fontWeight=FontWeight.Bold,fontSize=24.sp,letterSpacing=(-0.6).sp)}
@Composable fun Hint(text:String){Text(text,color=scheme.onSurfaceVariant,fontSize=13.sp,lineHeight=18.sp)}
@Composable fun Action(icon:ImageVector,name:String,f:()->Unit){IconButton(f){Icon(icon,name)}}
@Composable fun Field(label:String,v:String,num:Boolean=false,password:Boolean=false,f:(String)->Unit){
    OutlinedTextField(v,f,label={Text(label)},singleLine=true,shape=RoundedCornerShape(14.dp),
        modifier=Modifier.fillMaxWidth(),keyboardOptions=KeyboardOptions(keyboardType=when{num&&password->KeyboardType.NumberPassword;num->KeyboardType.Decimal;else->KeyboardType.Text}),
        visualTransformation=if(password) PasswordVisualTransformation() else VisualTransformation.None)
}
@Composable fun Choices(options:List<String>,value:String,set:(String)->Unit){
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        options.forEach{v->FilterChip(value==v,{set(v)},label={Text(v)},shape=CircleShape)}
    }
}
@Composable fun Pick(label:String,options:List<String>,value:String,set:(String)->Unit){
    var open by remember{mutableStateOf(false)}
    Box{
        Surface({open=true},shape=RoundedCornerShape(14.dp),color=scheme.surfaceVariant.copy(alpha=.45f)){
            Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically){
                Hint(label);Spacer(Modifier.width(12.dp));Text(value.ifEmpty{"Choose"},Modifier.weight(1f),fontWeight=FontWeight.Medium)
                Icon(Icons.Rounded.ExpandMore,null)
            }
        }
        DropdownMenu(open,{open=false},Modifier.heightIn(max=350.dp)){
            options.forEach{v->DropdownMenuItem(text={Text(v) },onClick={set(v);open=false})}
        }
    }
}
@Composable fun Toggle(label:String,value:Boolean,set:(Boolean)->Unit){
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(label,Modifier.weight(1f));Switch(value,set)}
}
@Composable fun Panel(body:@Composable ColumnScope.()->Unit){
    Surface(shape=round,modifier=Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp),content=body)}
}
@Composable fun Page(title:String,back:()->Unit,body:@Composable ColumnScope.()->Unit){
    BackHandler(onBack=back)
    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(horizontal=16.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){Action(Icons.Rounded.ArrowBack,"Back",back);Heading(title)}
        Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical=12.dp),verticalArrangement=Arrangement.spacedBy(12.dp),content=body)
    }
}
@Composable fun Confirm(text:String,close:()->Unit,ok:()->Unit){
    AlertDialog(onDismissRequest=close,title={Text("Please confirm")},text={Text(text)},dismissButton={TextButton(close){Text("Cancel")}},confirmButton={Button({ok();close()}){Text("Confirm")}})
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
            Scaffold(bottomBar={
                NavigationBar(containerColor=scheme.surface){
                    tabs.forEachIndexed{i,t->NavigationBarItem(selected=tab==i,onClick={tab=i},icon={Icon(icons[i],t)},label={Text(t,fontSize=11.sp,maxLines=1)})}
                }
            },floatingActionButton={
                if(tab==0||tab==2)FloatingActionButton({if(tab==2){account="";page="Account"}else draft=fresh()},shape=CircleShape,containerColor=ink,contentColor=lime){
                    Icon(Icons.Rounded.Add,"Add",Modifier.size(30.dp))
                }
            }){pad->
                Box(Modifier.padding(pad).padding(horizontal=16.dp)){
                    when(tab){
                        0,1->Journal(b,tab==1){draft=it}
                        2->Accounts(b,{account=it;page="Account"},{draft=it})
                        else->More{page=it}
                    }
                }
            }
        }
    }
}
