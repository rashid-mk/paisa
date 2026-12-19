package dev.paisa
import android.os.Build
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*

val rose = Color(0xffd44c79)
val round = RoundedCornerShape(26.dp)
val scheme @Composable get() = MaterialTheme.colorScheme
val app @Composable get() = LocalContext.current.applicationContext as Paisa
val modes = listOf("Daily","Calendar","Weekly","Monthly","Total")
val tabs = listOf("Activity","Insights","Accounts","More")
val icons = listOf(Icons.Outlined.Home, Icons.Outlined.DonutLarge, Icons.Outlined.AccountBalanceWallet, Icons.Outlined.GridView)

private fun lightScheme(primary: Color, container: Color, onContainer: Color) = lightColorScheme(
    primary=primary, onPrimary=Color.White,
    primaryContainer=container, onPrimaryContainer=onContainer,
    secondary=Color(0xff4c635c), onSecondary=Color.White,
    secondaryContainer=Color(0xffd0e8df), onSecondaryContainer=Color(0xff0b201b),
    tertiary=Color(0xff3b6374), onTertiary=Color.White,
    tertiaryContainer=Color(0xffc2e8fb), onTertiaryContainer=Color(0xff001f29),
    background=Color(0xfff4f7f4), onBackground=Color(0xff151d1a),
    surface=Color(0xfffbfdf9), onSurface=Color(0xff151d1a),
    surfaceVariant=Color(0xffdce5e0), onSurfaceVariant=Color(0xff414945),
    outline=Color(0xff717a75), outlineVariant=Color(0xffc3ccc6),
    error=Color(0xffb3261e), onError=Color.White,
    errorContainer=Color(0xfff9dedc), onErrorContainer=Color(0xff410e0b),
    inverseSurface=Color(0xff2a322f), inverseOnSurface=Color(0xffecf2ee), inversePrimary=Color(0xff7fd9bc),
    surfaceTint=primary, scrim=Color(0xff000000)
)
private fun darkScheme(primary: Color, container: Color, onContainer: Color) = darkColorScheme(
    primary=primary, onPrimary=Color(0xff00382c),
    primaryContainer=container, onPrimaryContainer=onContainer,
    secondary=Color(0xffb4ccc3), onSecondary=Color(0xff1f352f),
    secondaryContainer=Color(0xff354b45), onSecondaryContainer=Color(0xffd0e8df),
    tertiary=Color(0xffa5ccdf), onTertiary=Color(0xff053544),
    tertiaryContainer=Color(0xff254c5c), onTertiaryContainer=Color(0xffc2e8fb),
    onBackground=Color(0xffdfe5e1),
    onSurface=Color(0xffdfe5e1),
    onSurfaceVariant=Color(0xffc0c9c3),
    outline=Color(0xff8a938e), outlineVariant=Color(0xff414945),
    error=Color(0xfff2b8b5), onError=Color(0xff601410),
    errorContainer=Color(0xff8c1d18), onErrorContainer=Color(0xfff9dedc),
    inverseSurface=Color(0xffdfe5e1), inverseOnSurface=Color(0xff2a322f), inversePrimary=Color(0xff006b57),
    surfaceTint=primary, scrim=Color(0xff000000)
)

private val paisaType: Typography = Typography().let{base->base.copy(
    headlineLarge=base.headlineLarge.copy(fontWeight=FontWeight.Bold, letterSpacing=(-0.6).sp),
    headlineMedium=base.headlineMedium.copy(fontWeight=FontWeight.Bold, letterSpacing=(-0.5).sp),
    headlineSmall=base.headlineSmall.copy(fontWeight=FontWeight.Bold, letterSpacing=(-0.3).sp),
    titleLarge=base.titleLarge.copy(fontWeight=FontWeight.Bold, letterSpacing=(-0.2).sp),
    titleMedium=base.titleMedium.copy(fontWeight=FontWeight.SemiBold),
    titleSmall=base.titleSmall.copy(fontWeight=FontWeight.SemiBold),
    labelLarge=base.labelLarge.copy(fontWeight=FontWeight.SemiBold)
)}
private val paisaShapes = Shapes(
    small=RoundedCornerShape(12.dp), medium=RoundedCornerShape(18.dp),
    large=RoundedCornerShape(24.dp), extraLarge=RoundedCornerShape(32.dp)
)

// Apply after accent selection so wallpaper colours also get a true black canvas.
internal fun ColorScheme.amoled() = copy(
    background=Color.Black, surfaceDim=Color.Black, surfaceContainerLowest=Color.Black,
    surface=Color(0xff101010), surfaceContainerLow=Color(0xff101010),
    surfaceContainer=Color(0xff181818), surfaceContainerHigh=Color(0xff202020),
    surfaceContainerHighest=Color(0xff292929), surfaceBright=Color(0xff333333),
    surfaceVariant=Color(0xff252525), outlineVariant=Color(0xff484848)
)

@Composable fun PaisaTheme(dark:Boolean, accent:String, content:@Composable ()->Unit){
    val ctx=LocalContext.current
    val configuration=androidx.compose.ui.platform.LocalConfiguration.current
    val colors=remember(dark,accent,configuration){
        val wallpaper=if(accent=="Dynamic" && Build.VERSION.SDK_INT>=31){
            if(dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }else null
        paisaColors(dark,accent,wallpaper)
    }
    MaterialTheme(colorScheme=colors, typography=paisaType, shapes=paisaShapes, content=content)
}

internal val staticAccents=listOf("Pastel","Iris","Teal","Blue","Plum")

internal fun paisaColors(dark:Boolean,accent:String,wallpaper:ColorScheme?=null):ColorScheme {
    val base=when(accent){
        "Dynamic" -> wallpaper ?: return paisaColors(dark,"Pastel")
        "Pastel"->if(dark) darkScheme(Tone.Lime.glow,Tone.Lime.night,Tone.Lime.glow).copy(
            onPrimary=Tone.Lime.ink,secondaryContainer=Tone.Sky.night,onSecondaryContainer=Tone.Sky.glow,
            tertiaryContainer=Tone.Rose.night,onTertiaryContainer=Tone.Rose.glow)
        else lightScheme(Color(0xff202229),Tone.Lime.paper,Tone.Lime.ink).copy(
            secondaryContainer=Tone.Sky.paper,onSecondaryContainer=Tone.Sky.ink,
            tertiaryContainer=Tone.Rose.paper,onTertiaryContainer=Tone.Rose.ink)
        "Iris"->if(dark)darkColorScheme(
            primary=Color(0xffcac0ff),onPrimary=Color(0xff2f205e),primaryContainer=Color(0xff493883),onPrimaryContainer=Color(0xffebe6ff),
            secondaryContainer=Color(0xff3c3852),onSecondaryContainer=Color(0xffeae5fe),tertiaryContainer=Color(0xff354e45),onTertiaryContainer=Color(0xffb5f6d9),
            onSurface=Color(0xfff5f1ff),onSurfaceVariant=Color(0xffcac6d6))
        else lightColorScheme(
            primary=Color(0xff5642b5),onPrimary=Color.White,primaryContainer=Color(0xffe4ddff),onPrimaryContainer=Color(0xff2c195f),
            secondaryContainer=Color(0xffebe6f7),onSecondaryContainer=Color(0xff39334f),tertiaryContainer=Color(0xffc9f1dd),onTertiaryContainer=Color(0xff0f4638),
            background=Color(0xfff3f2f9),onBackground=Color(0xff1d1b28),surface=Color.White,surfaceVariant=Color(0xffe7e4f0),
            onSurface=Color(0xff1d1b28),onSurfaceVariant=Color(0xff555268),outlineVariant=Color(0xffd3cfdf))
        "Blue"->if(dark) darkScheme(Color(0xffaec6ff),Color(0xff173a84),Color(0xffd9e2ff)) else lightScheme(Color(0xff3357a8),Color(0xffd9e2ff),Color(0xff001944))
        "Plum"->if(dark) darkScheme(Color(0xfff2b3e4),Color(0xff6a2b60),Color(0xfffcd7f1)) else lightScheme(Color(0xff85427a),Color(0xfffcd7f1),Color(0xff380038))
        else->if(dark) darkScheme(Color(0xff7fd9bc),Color(0xff005142),Color(0xffbff2e2)) else lightScheme(Color(0xff006b57),Color(0xffc2f3e3),Color(0xff002019))
    }
    return if(dark) base.amoled() else base.copy(
        background=Color(0xfff4f5f7), onBackground=Color(0xff191c24),
        surface=Color.White, surfaceBright=Color.White, onSurface=Color(0xff191c24),
        surfaceVariant=Color(0xffe7eaf0), onSurfaceVariant=Color(0xff555e6d),
        outlineVariant=Color(0xffd5dae2), surfaceContainer=Color(0xffeef0f5),
        surfaceContainerHigh=Color(0xfff1f3f7),surfaceContainerHighest=Color(0xffe7eaf0)
    )
}

@Composable fun Heading(name:String, modifier:Modifier=Modifier){Text(name,modifier,style=MaterialTheme.typography.headlineSmall, maxLines=2,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)}
@Composable fun Hint(text:String, modifier:Modifier=Modifier, maxLines:Int=Int.MAX_VALUE){Text(text,modifier,color=scheme.onSurfaceVariant,style=MaterialTheme.typography.bodySmall,lineHeight=18.sp,maxLines=maxLines,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)}
@Composable fun SectionLabel(text:String){Text(text,color=scheme.onSurface,style=MaterialTheme.typography.titleMedium,modifier=Modifier.padding(start=4.dp,top=10.dp,bottom=5.dp))}
@Composable fun Action(icon:ImageVector,name:String,f:()->Unit){IconButton(f){Icon(icon,name,tint=scheme.onSurfaceVariant)}}
@Composable fun Field(label:String,v:String,num:Boolean=false,password:Boolean=false,f:(String)->Unit){
    OutlinedTextField(v,f,label={Text(label)},singleLine=true,shape=RoundedCornerShape(16.dp),
        colors=OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor=scheme.outlineVariant,focusedBorderColor=scheme.primary,
            unfocusedContainerColor=scheme.surface,focusedContainerColor=scheme.surface),
        modifier=Modifier.fillMaxWidth(),
        keyboardOptions=KeyboardOptions(keyboardType=when{num&&password->KeyboardType.NumberPassword;num->KeyboardType.Decimal;else->KeyboardType.Text}),
        visualTransformation=if(password) PasswordVisualTransformation() else VisualTransformation.None)
}
@OptIn(ExperimentalLayoutApi::class)
@Composable fun Choices(options:List<String>,value:String,set:(String)->Unit){
    val compact=options==types || options==modes+"Custom"
    val visible=if(compact)options.take(3) else options
    FlowRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(3.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
        visible.forEach{v->
            val selected=value==v
            Box(Modifier.heightIn(min=48.dp).clip(CircleShape)
                .background(if(selected)actionFill else scheme.surfaceVariant)
                .selectable(selected=selected,role=Role.RadioButton,onClick={set(v)})
                .padding(horizontal=if(compact)10.dp else 13.dp,vertical=10.dp),contentAlignment=Alignment.Center){
                Text(v,style=MaterialTheme.typography.labelLarge,color=if(selected)actionText else scheme.onSurfaceVariant)
            }
        }
        if(compact){
            var open by remember{mutableStateOf(false)}
            Box{
                val active=value !in visible
                Surface({open=true},color=if(active)actionFill else scheme.surfaceVariant,
                    contentColor=if(active)actionText else scheme.onSurfaceVariant,shape=CircleShape){
                    Row(Modifier.heightIn(min=48.dp).padding(horizontal=10.dp),verticalAlignment=Alignment.CenterVertically){
                        if(active)Text(value,style=MaterialTheme.typography.labelLarge)
                        Icon(Icons.Rounded.ExpandMore,"More options")
                    }
                }
                DropdownMenu(expanded=open,onDismissRequest={open=false}){
                    options.drop(3).forEach{option->DropdownMenuItem(text={Text(option)},onClick={open=false;set(option)})}
                }
            }
        }
    }
}
@Composable fun Pick(label:String,options:List<String>,value:String,set:(String)->Unit){
    var open by remember{mutableStateOf(false)}
    Box{
        Surface({open=true},shape=RoundedCornerShape(18.dp),color=scheme.surfaceVariant.copy(alpha=.62f)){
            Row(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=13.dp),verticalAlignment=Alignment.CenterVertically){
                Hint(label);Spacer(Modifier.width(12.dp));Text(value.ifEmpty{"Choose"},Modifier.weight(1f),style=MaterialTheme.typography.bodyLarge,fontWeight=FontWeight.Medium)
                Icon(Icons.Rounded.ExpandMore,null,tint=scheme.onSurfaceVariant)
            }
        }
        DropdownMenu(open,{open=false},Modifier.heightIn(max=350.dp),shape=RoundedCornerShape(16.dp),
            containerColor=scheme.surface){
            options.forEach{v->DropdownMenuItem(text={Text(v) },onClick={set(v);open=false})}
        }
    }
}
@Composable fun Toggle(label:String,value:Boolean,detail:String="",set:(Boolean)->Unit){
    Row(Modifier.fillMaxWidth().toggleable(value,role=Role.Switch,onValueChange=set).padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically){
        Column(Modifier.weight(1f).padding(end=12.dp)){
            Text(label,style=MaterialTheme.typography.bodyLarge)
            if(detail.isNotEmpty())Hint(detail)
        }
        Switch(value,null)
    }
}
@Composable fun Panel(body:@Composable ColumnScope.()->Unit){
    Surface(shape=round,color=scheme.surface,modifier=Modifier.fillMaxWidth()){
        Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp),content=body)
    }
}
@Composable fun Page(title:String,back:()->Unit,footer:(@Composable ()->Unit)?=null,body:@Composable ColumnScope.()->Unit){
    BackHandler(onBack=back)
    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(horizontal=16.dp)){
        Row(Modifier.padding(top=6.dp,bottom=4.dp),verticalAlignment=Alignment.CenterVertically){
            Surface(onClick=back,shape=CircleShape,color=scheme.surface){
                Box(Modifier.size(48.dp),contentAlignment=Alignment.Center){Icon(Icons.Rounded.ArrowBack,"Back",tint=scheme.onSurface)}
            }
            Spacer(Modifier.width(12.dp))
            Heading(title)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical=10.dp),verticalArrangement=Arrangement.spacedBy(10.dp),content=body)
        footer?.invoke()
    }
}
@Composable fun Confirm(text:String,close:()->Unit,ok:()->Unit){
    AlertDialog(onDismissRequest=close,shape=round,containerColor=scheme.surface,
        title={Text("Please confirm")},text={Text(text)},
        dismissButton={TextButton(close){Text("Cancel")}},confirmButton={Button({ok();close()}){Text("Confirm")}})
}
