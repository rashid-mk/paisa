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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*

@Composable fun Files(b:Book){
    val a=app
    var pass by remember{mutableStateOf("")}
    var mode by remember{mutableStateOf("")}
    var preview by remember{mutableStateOf<Preview?>(null)}
    var message by remember{mutableStateOf("")}
    var confirm by remember{mutableStateOf(false)}
    val read=rememberLauncherForActivityResult(OpenDocument()){uri->
        if(uri!=null){
            val action=mode
            val password=pass
            message="Reading…"
            a.launch{
                try{
                    preview=a.contentResolver.openInputStream(uri)!!.use{
                        if(action=="Restore")Preview(b,a.restore(it,password),emptyList(),0,"This replaces the entire ledger and settings.",true)
                        else a.migrate(b,it)
                    }
                }finally{message=""}
            }
        }
    }
    val write=rememberLauncherForActivityResult(CreateDocument("application/octet-stream")){uri->
        if(uri!=null){
            val password=pass
            val action=mode
            a.launch{
                if(action=="Schedule")a.schedule(uri,password)
                else a.archive(b,password,a.contentResolver.openOutputStream(uri,"wt")!!)
                message="Backup written"
            }
        }
    }
    val csv=rememberLauncherForActivityResult(CreateDocument("text/csv")){uri->
        if(uri!=null)a.launch{
            a.contentResolver.openOutputStream(uri,"wt")!!.bufferedWriter().use{it.write(b.csv())}
            message="CSV exported"
        }
    }
    val excel=rememberLauncherForActivityResult(CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")){uri->
        if(uri!=null)a.launch{
            b.xlsx(a.contentResolver.openOutputStream(uri,"wt")!!)
            message="Excel workbook exported"
        }
    }
    val photos=rememberLauncherForActivityResult(OpenMultipleDocuments()){uris->
        if(uris.isNotEmpty())a.launch{
            val expected=b.rows.filter{it.receipt.isBlank()&&it.photoName.isNotBlank()}.map{it.photoName}.toSet()
            val matched=mutableMapOf<String,String>()
            for(uri in uris){
                val name=a.contentResolver.query(uri,arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),null,null,null)?.use{if(it.moveToFirst())it.getString(0) else null}?:continue
                if(name !in expected||name in matched)continue
                val id=uid()
                a.photo(id).writeBytes(a.contentResolver.openInputStream(uri)!!.use{it.limited(10*1024*1024)})
                matched[name]=id
            }
            a.update{old->
                require(old==b){"Records changed. Retry matching."}
                old.copy(rows=old.rows.map{t->if(t.receipt.isEmpty()&&t.photoName in matched)t.copy(receipt=matched.getValue(t.photoName)) else t})
            }
            message="Matched ${matched.size} of ${uris.size} files by name"
        }
    }
    val p=preview
    if(p!=null){
        Panel{
            Heading("Review changes")
            Hint(p.info)
            Surface(shape=RoundedCornerShape(16.dp),color=scheme.primaryContainer){
                Text("${p.result.rows.size} total entries · ${p.duplicates} duplicates · ${p.issues.size} skipped",
                    Modifier.padding(horizontal=14.dp,vertical=10.dp),color=scheme.onPrimaryContainer,fontWeight=FontWeight.SemiBold)
            }
            val balances=remember(p){p.result.balances()}
            balances.forEach{(name,v)->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                Text(name,fontWeight=FontWeight.Medium);Text(money(v),fontWeight=FontWeight.SemiBold)
            }}
            HorizontalDivider(color=scheme.outlineVariant.copy(alpha=.5f))
            Text("Monthly income / spending",fontWeight=FontWeight.Bold)
            val months=remember(p){p.result.rows.groupBy{it.date.take(7)}.toSortedMap().mapValues{(_,v)->money(v.sumOf{it.income()})+" / "+money(v.sumOf{it.spent()})}}
            months.forEach{(m,totals)->Hint("$m   $totals")}
            if(p.issues.isNotEmpty())LazyColumn(Modifier.height(180.dp)){items(p.issues){Hint(it)}}
            Button({confirm=true},Modifier.fillMaxWidth().height(50.dp),shape=RoundedCornerShape(16.dp)){Text(if(p.restore)"Replace ledger" else "Import supported entries")}
            TextButton({preview=null},Modifier.fillMaxWidth()){Text("Discard preview")}
            if(confirm)Confirm("Have you verified balances and reviewed skipped rows? ${p.info}",{confirm=false}){
                a.launch{
                    a.update{require(it==p.base){"Ledger changed. Run preview again."};p.result}
                    preview=null;message="Saved";pass=""
                }
            }
        }
    }else{
        Panel{
            SectionLabel("Import and export")
            Heading("Move your history")
            Hint("Select a copy of a Money Manager SQLite backup, Excel (.xlsx) or UTF-8 CSV. Check totals before importing.")
            Button({mode="Import";read.launch(arrayOf("*/*"))},Modifier.fillMaxWidth().height(50.dp),shape=RoundedCornerShape(16.dp)){Text("Preview import")}
            OutlinedButton({photos.launch(arrayOf("image/*"))},Modifier.fillMaxWidth().height(48.dp),shape=RoundedCornerShape(16.dp)){Text("Match receipt files by name")}
            Hint("Only applies to imports with filename metadata. Otherwise attach receipts in the entry editor.")
            HorizontalDivider(color=scheme.outlineVariant.copy(alpha=.5f))
            OutlinedButton({excel.launch("Paisa-${today()}.xlsx")},Modifier.fillMaxWidth().height(48.dp),shape=RoundedCornerShape(16.dp)){Text("Export unencrypted Excel")}
            OutlinedButton({csv.launch("Paisa-${today()}.csv")},Modifier.fillMaxWidth().height(48.dp),shape=RoundedCornerShape(16.dp)){Text("Export unencrypted CSV")}
        }
        Panel{
            SectionLabel("Encrypted backups")
            Heading("Safe backups")
            Hint("Use a unique passphrase of 10+ characters. Keep it safely. It is required to recover your data on another phone.")
            Field("Backup passphrase",pass,password=true){pass=it}
            Button({mode="Backup";write.launch("Paisa-${today()}.paisa")},Modifier.fillMaxWidth().height(50.dp),shape=RoundedCornerShape(16.dp),enabled=pass.length>=10){Text("Save backup")}
            OutlinedButton({mode="Restore";read.launch(arrayOf("*/*"))},Modifier.fillMaxWidth().height(48.dp),shape=RoundedCornerShape(16.dp),enabled=pass.length>=10){Text("Preview restore")}
            Hint("Choose a writable document in local storage or Google Drive if available. Scheduled backups overwrite this file daily. Keep a separate recovery copy.")
            OutlinedButton({mode="Schedule";write.launch("Paisa-daily.paisa")},Modifier.fillMaxWidth().height(48.dp),shape=RoundedCornerShape(16.dp),enabled=pass.length>=10){Text("Schedule daily backup")}
            if(a.prefs.contains("dest")){
                Hint("Last scheduled backup: "+a.prefs.getString("last","Pending"))
                TextButton({a.prefs.edit().remove("dest").remove("secret").apply();message="Scheduling stopped"}){Text("Stop scheduled backups",color=scheme.error)}
            }
            Hint(a.prefs.getString("workerError","")?:"")
            if(message.isNotBlank())Text(message,color=scheme.primary,fontWeight=FontWeight.SemiBold)
        }
    }
}
