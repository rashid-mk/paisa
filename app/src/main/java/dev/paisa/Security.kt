package dev.paisa
import android.content.*
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.*
import kotlinx.coroutines.*

import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.provider.Settings as AndroidSettings
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.*
import androidx.compose.foundation.text.KeyboardOptions

fun Paisa.hasPin()=!prefs.getString("pin","").isNullOrEmpty()
fun Paisa.usesBiometrics()=prefs.getBoolean("bio",false)
fun Paisa.secure()=hasPin()||usesBiometrics()
@Suppress("DEPRECATION")
fun Paisa.bioAvailable():Boolean {
    val manager=getSystemService(BiometricManager::class.java)
    val status=if(Build.VERSION.SDK_INT>=30)manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) else manager.canAuthenticate()
    return status==BiometricManager.BIOMETRIC_SUCCESS
}
private suspend fun Paisa.checkPin(pin:String):String?=withContext(Dispatchers.IO){
    if(prefs.getLong("retry",0)>System.currentTimeMillis())return@withContext "Please wait a few seconds and try again."
    val ok=verify(pin)
    prefs.edit().putLong("retry",if(ok)0 else System.currentTimeMillis()+5000).commit()
    if(ok)null else "That PIN didn’t match. Try again in five seconds."
}
@Suppress("DEPRECATION")
private fun MainActivity.prompt(signal:CancellationSignal,title:String,allowCredential:Boolean,error:(String)->Unit,ok:()->Unit){
    try{
        val builder=BiometricPrompt.Builder(this).setTitle(title)
        if(allowCredential){
            if(Build.VERSION.SDK_INT>=30)builder.setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
            else builder.setDeviceCredentialAllowed(true)
        }else builder.setNegativeButton("Cancel",mainExecutor){_,_->error("")}
        builder.build().authenticate(signal,mainExecutor,object:BiometricPrompt.AuthenticationCallback(){
            override fun onAuthenticationSucceeded(result:BiometricPrompt.AuthenticationResult){
                if(!signal.isCanceled)ok()
            }
            override fun onAuthenticationError(code:Int,text:CharSequence){
                if(!signal.isCanceled)error(if(code==10||code==13||code==5)"" else text.toString())
            }
        })
    }catch(_:Exception){error("Couldn’t open phone authentication. Check your phone’s security settings.")}
}

@Composable private fun PinField(label:String,value:String,onValue:(String)->Unit){
    OutlinedTextField(value,{if(it.length<=24&&it.all{ch->ch in '0'..'9'})onValue(it)},
        Modifier.fillMaxWidth(),label={Text(label)},shape=RoundedCornerShape(20.dp),singleLine=true,
        visualTransformation=PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.NumberPassword))
}
@Composable fun UnlockScreen(host:MainActivity,unlock:()->Unit){
    val a=app
    val scope=rememberCoroutineScope()
    var value by remember{mutableStateOf("")}
    var error by remember{mutableStateOf("")}
    var checking by remember{mutableStateOf(false)}
    val signal=remember{CancellationSignal()}
    DisposableEffect(Unit){onDispose{signal.cancel()}}
    val pin=a.hasPin()
    fun usePhone(){host.prompt(signal,"Unlock Paisa",!pin,{error=it},unlock)}
    LaunchedEffect(Unit){if(a.usesBiometrics())usePhone()}
    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(28.dp),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(16.dp)){
        Spacer(Modifier.height(44.dp))
        PaisaMark(88)
        Heading("Unlock Paisa")
        Hint(if(pin)"Enter your Paisa PIN to see your accounts." else "Use your fingerprint, face or phone screen lock.")
        if(pin){
            PinField("Paisa PIN",value){value=it}
            Button({
                val input=value
                checking=true
                scope.launch{
                    val problem=a.checkPin(input)
                    checking=false
                    if(problem==null)unlock() else{value="";error=problem}
                }
            },Modifier.fillMaxWidth().heightIn(min=52.dp),enabled=!checking&&value.length>=6){Text(if(checking)"Checking…" else "Unlock")}
        }
        if(a.usesBiometrics())FilledTonalButton({usePhone()},Modifier.fillMaxWidth().heightIn(min=52.dp)){
            Icon(Icons.Rounded.Fingerprint,null);Spacer(Modifier.width(8.dp))
            Text(if(pin)"Use fingerprint or face" else "Use phone unlock")
        }
        if(error!="")Text(error,color=scheme.error)
    }
}

private enum class Step { HOME, VERIFY, CREATE, REPEAT, REMOVE }
private enum class Change { PIN, ENABLE, DISABLE, REMOVE }

@Composable fun SecuritySettings(){
    val a=app
    val host=LocalContext.current as MainActivity
    val scope=rememberCoroutineScope()
    var pin by remember{mutableStateOf(a.hasPin())}
    var bio by remember{mutableStateOf(a.usesBiometrics())}
    var available by remember{mutableStateOf(a.bioAvailable())}
    var step by remember{mutableStateOf(Step.HOME)}
    var action by remember{mutableStateOf(Change.PIN)}
    var input by remember{mutableStateOf("")}
    var first by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf("")}
    var status by remember{mutableStateOf("")}
    var signal by remember{mutableStateOf<CancellationSignal?>(null)}
    fun reset(){
        input="";first="";error="";step=Step.HOME;busy=false
        signal?.cancel();signal=null
    }
    DisposableEffect(host){
        val observer=androidx.lifecycle.LifecycleEventObserver{_,event->
            if(event==androidx.lifecycle.Lifecycle.Event.ON_RESUME)available=a.bioAvailable()
            if(event==androidx.lifecycle.Lifecycle.Event.ON_STOP && !busy)reset()
        }
        host.lifecycle.addObserver(observer)
        onDispose{host.lifecycle.removeObserver(observer);signal?.cancel()}
    }
    fun updateBio(enabled:Boolean){
        a.prefs.edit().putBoolean("bio",enabled).apply()
        bio=enabled
        status=if(enabled)"Biometric unlock is on." else "Biometric unlock is off."
        reset()
    }
    fun afterVerification(){
        when(action){
            Change.PIN->step=Step.CREATE
            Change.REMOVE->step=Step.REMOVE
            Change.DISABLE->updateBio(false)
            Change.ENABLE->{
                step=Step.HOME
                val token=CancellationSignal();signal=token
                host.prompt(token,"Enable biometric unlock",false,{error=it}){updateBio(true)}
            }
        }
    }
    fun begin(change:Change){
        reset();status="";action=change
        if(pin)step=Step.VERIFY
        else if(bio){
            val token=CancellationSignal();signal=token
            host.prompt(token,"Confirm it’s you",true,{error=it}){afterVerification()}
        }else afterVerification()
    }
    if(step!=Step.HOME)BackHandler{if(!busy)reset()}
    if(step==Step.HOME){
        val enabled=pin||bio
        val statusTone=if(enabled)Tone.Lime else Tone.Rose
        Surface(color=statusTone.fill,contentColor=statusTone.text,shape=round){
            Column(Modifier.fillMaxWidth().padding(22.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                Seal(if(enabled)Icons.Rounded.VerifiedUser else Icons.Rounded.LockOpen,58)
                Heading(if(enabled)"App lock is on" else "App lock is off")
                Text(when{
                    pin&&bio->"Use your fingerprint, face or Paisa PIN when you return."
                    pin->"Paisa will ask for your PIN each time you return."
                    bio->"You can also use your phone’s screen lock if biometrics are unavailable."
                    else->"Anyone using your unlocked phone can see your money. Choose a way to lock Paisa below."
                },style=MaterialTheme.typography.bodyMedium)
            }
        }
        if(status.isNotEmpty()) Text(status,color=scheme.primary)
        if(error.isNotEmpty()) Text(error,color=scheme.error)
        SectionLabel("Ways to unlock")
        SettingLink(Icons.Rounded.Fingerprint,"Fingerprint or face",
            if(!available)"Set up biometrics on this phone" else if(bio)"On · Tap to disable" else "Use the biometrics saved on your phone",
            0,2,{
                if(!available&&!bio){
                    val intent=Intent(if(Build.VERSION.SDK_INT>=30)AndroidSettings.ACTION_BIOMETRIC_ENROLL else AndroidSettings.ACTION_SECURITY_SETTINGS)
                    runCatching{host.startActivity(intent)}.onFailure{error="Open Security in your phone settings."}
                }else begin(if(bio)Change.DISABLE else Change.ENABLE)
            },if(available||bio)bio else null)
        SettingLink(Icons.Rounded.Dialpad,if(pin)"Change Paisa PIN" else "Set a Paisa PIN",
            if(pin)"Enter your current PIN first" else "Choose a separate code for this app",1,2,{begin(Change.PIN)})
        Hint("Your phone checks your fingerprint or face. Paisa never receives your biometric data.")
        if(enabled)OutlinedButton({begin(Change.REMOVE)},Modifier.fillMaxWidth().heightIn(min=50.dp)){
            Text("Turn off app lock",color=scheme.error)
        }
    }else if(step==Step.REMOVE){
        Panel{
            Heading("Turn off app lock?")
            Text("Anyone with access to your unlocked phone will be able to open Paisa.")
            Button({
                a.prefs.edit().remove("pin").remove("retry").remove("bio").apply()
                pin=false;bio=false;status="App lock removed.";reset()
            },colors=ButtonDefaults.buttonColors(containerColor=scheme.error)){Text("Turn off app lock")}
            TextButton({reset()}){Text("Keep app locked")}
        }
    }else Panel{
        SectionLabel(if(step==Step.VERIFY)"Verify your identity" else if(step==Step.CREATE)"Step 1 of 2" else "Step 2 of 2")
        Heading(when(step){Step.VERIFY->"Enter your current PIN";Step.CREATE->"Choose a PIN";else->"Confirm your PIN"})
        Hint(if(step==Step.CREATE)"Use 6 to 24 digits you’ll remember. A forgotten PIN can’t be recovered." else if(step==Step.REPEAT)"Type your new PIN again." else "This protects your lock settings.")
        PinField("Paisa PIN",input){input=it;error=""}
        if(error!="")Text(error,color=scheme.error)
        Button({
            val value=input
            when(step){
                Step.VERIFY->{
                    busy=true
                    scope.launch{
                        val issue=a.checkPin(value)
                        busy=false;input=""
                        if(issue==null)afterVerification()else error=issue
                    }
                }
                Step.CREATE->{first=value;input="";step=Step.REPEAT}
                Step.REPEAT->if(value!=first){error="Those PINs don’t match. Try again.";input=""}else{
                    busy=true
                    scope.launch{
                        withContext(Dispatchers.IO){a.pin(value)}
                        pin=true;status="PIN saved.";reset()
                    }
                }
                else->Unit
            }
        },Modifier.fillMaxWidth().heightIn(min=52.dp),enabled=input.length>=6&&!busy){
            Text(if(busy)"Please wait…" else if(step==Step.REPEAT)"Save PIN" else "Continue")
        }
        TextButton({reset()},enabled=!busy){Text("Cancel")}
    }
}
