package dev.paisa
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*

val ink = Color(0xff0e3b34)
val lime = Color(0xffcdf59a)
val rose = Color(0xffcf505c)
val heroStart = Color(0xff0b3731)
val heroEnd = Color(0xff17695a)
val round = RoundedCornerShape(24.dp)
val scheme @Composable get() = MaterialTheme.colorScheme
val app @Composable get() = LocalContext.current.applicationContext as Paisa
val modes = listOf("Daily","Calendar","Weekly","Monthly","Total")
val tabs = listOf("Transactions","Stats","Accounts","More")
val icons = listOf(Icons.Rounded.ReceiptLong, Icons.Rounded.DonutLarge, Icons.Rounded.AccountBalanceWallet, Icons.Rounded.GridView)

val heroBrush = Brush.linearGradient(listOf(heroStart, heroEnd))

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
    background=Color(0xff0e1513), onBackground=Color(0xffdfe5e1),
    surface=Color(0xff141c19), onSurface=Color(0xffdfe5e1),
    surfaceVariant=Color(0xff414945), onSurfaceVariant=Color(0xffc0c9c3),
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

@Composable fun PaisaTheme(dark:Boolean, accent:String, content:@Composable ()->Unit){
    val ctx=LocalContext.current
    val colors=remember(dark,accent){
        val dynamic=accent=="Dynamic"&&Build.VERSION.SDK_INT>=31
        if(dynamic){
            if(dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }else when(accent){
            "Blue"->if(dark) darkScheme(Color(0xffaec6ff),Color(0xff173a84),Color(0xffd9e2ff)) else lightScheme(Color(0xff3357a8),Color(0xffd9e2ff),Color(0xff001944))
            "Plum"->if(dark) darkScheme(Color(0xfff2b3e4),Color(0xff6a2b60),Color(0xfffcd7f1)) else lightScheme(Color(0xff85427a),Color(0xfffcd7f1),Color(0xff380038))
            else->if(dark) darkScheme(Color(0xff7fd9bc),Color(0xff005142),Color(0xffbff2e2)) else lightScheme(Color(0xff006b57),Color(0xffc2f3e3),Color(0xff002019))
        }
    }
    MaterialTheme(colorScheme=colors, typography=paisaType, shapes=paisaShapes, content=content)
}

@Composable fun Heading(name:String, modifier:Modifier=Modifier){Text(name,modifier,style=MaterialTheme.typography.headlineSmall)}
@Composable fun Hint(text:String, modifier:Modifier=Modifier, maxLines:Int=Int.MAX_VALUE){Text(text,modifier,color=scheme.onSurfaceVariant,style=MaterialTheme.typography.bodySmall,lineHeight=18.sp,maxLines=maxLines,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)}
@Composable fun SectionLabel(text:String){Text(text.uppercase(),color=scheme.primary,style=MaterialTheme.typography.labelMedium,letterSpacing=1.1.sp,modifier=Modifier.padding(top=8.dp,bottom=2.dp))}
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
    FlowRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(2.dp)){
        options.forEach{v->FilterChip(value==v,{set(v)},label={Text(v)},shape=CircleShape,
            colors=FilterChipDefaults.filterChipColors(
                containerColor=scheme.surfaceVariant.copy(alpha=.55f),
                selectedContainerColor=scheme.primary,selectedLabelColor=scheme.onPrimary))}
    }
}
@Composable fun Pick(label:String,options:List<String>,value:String,set:(String)->Unit){
    var open by remember{mutableStateOf(false)}
    Box{
        Surface({open=true},shape=RoundedCornerShape(16.dp),color=scheme.surfaceVariant.copy(alpha=.45f),
            border=BorderStroke(1.dp,scheme.outlineVariant.copy(alpha=.7f))){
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
@Composable fun Toggle(label:String,value:Boolean,set:(Boolean)->Unit){
    Row(Modifier.fillMaxWidth().clickable{set(!value)}.padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically){
        Text(label,Modifier.weight(1f),style=MaterialTheme.typography.bodyLarge)
        Switch(value,set)
    }
}
@Composable fun Panel(body:@Composable ColumnScope.()->Unit){
    Surface(shape=round,color=scheme.surface,border=BorderStroke(1.dp,scheme.outlineVariant.copy(alpha=.55f)),modifier=Modifier.fillMaxWidth()){
        Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp),content=body)
    }
}
@Composable fun Page(title:String,back:()->Unit,body:@Composable ColumnScope.()->Unit){
    BackHandler(onBack=back)
    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(horizontal=16.dp)){
        Row(Modifier.padding(top=6.dp,bottom=4.dp),verticalAlignment=Alignment.CenterVertically){
            Surface(onClick=back,shape=CircleShape,color=scheme.surfaceVariant.copy(alpha=.6f)){
                Box(Modifier.size(42.dp),contentAlignment=Alignment.Center){Icon(Icons.Rounded.ArrowBack,"Back",tint=scheme.onSurface)}
            }
            Spacer(Modifier.width(12.dp))
            Heading(title)
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical=10.dp),verticalArrangement=Arrangement.spacedBy(12.dp),content=body)
    }
}
@Composable fun Confirm(text:String,close:()->Unit,ok:()->Unit){
    AlertDialog(onDismissRequest=close,shape=round,containerColor=scheme.surface,
        title={Text("Please confirm")},text={Text(text)},
        dismissButton={TextButton(close){Text("Cancel")}},confirmButton={Button({ok();close()}){Text("Confirm")}})
}
