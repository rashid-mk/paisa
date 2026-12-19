package dev.paisa
import android.app.*
import android.appwidget.*
import android.content.*
import android.widget.RemoteViews
import androidx.room.*
import androidx.work.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.TimeUnit
import java.io.File
import com.google.gson.Gson

val json=Gson()
@androidx.room.Entity data class Config(@PrimaryKey val key:Int=1,val body:String)
@androidx.room.Entity data class Processed(@PrimaryKey val id:String)
@Dao interface Records {
    @Query("SELECT id FROM Processed") fun processed():List<String>
    @Insert fun insertIds(ids:List<Processed>)
    @Delete fun deleteIds(ids:List<Processed>)
    @Query("SELECT * FROM Tx ORDER BY date DESC,time DESC,rowid DESC") fun all():List<Tx>
    @Query("SELECT body FROM Config WHERE `key`=1") fun settings():String?
    @Upsert fun put(rows:List<Tx>)
    @Upsert fun set(config:Config)
    @Delete fun remove(rows:List<Tx>)
}
@Database(entities=[Config::class,Tx::class,Processed::class],version=1)
abstract class Vault:RoomDatabase(){ abstract fun records():Records }

class Paisa:Application(){
    val prefs by lazy{getSharedPreferences("device",MODE_PRIVATE)}
    private val db by lazy{ Room.databaseBuilder(this,Vault::class.java,"ledger.db").build() }
    val book=MutableStateFlow<Book?>(null)
    val io=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    val error=MutableStateFlow("")
    fun photo(name:String)=File(filesDir,name)
    override fun onCreate(){
        super.onCreate()
        launch{update{it.advance()}}
        WorkManager.getInstance(this).enqueueUniquePeriodicWork("daily",ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<Daily>(6,TimeUnit.HOURS).build())
    }
    fun launch(f:suspend ()->Unit)=io.launch{
        try { f() } catch(e:Exception){ error.value=e.message?:"Operation failed" }
    }
    @Synchronized fun update(change:(Book)->Book):Book {
        val dao=db.records()
        val before=book.value?: Book(dao.settings()?.let{json.fromJson(it,Settings::class.java).copy(seen=dao.processed().toSet())}?:Settings(),dao.all())
        val after=change(before)
        if(after===before&&book.value!=null)return before
        val same=before.s==after.s && before.rows==after.rows
        if(same){
            if(book.value==null){after.timeline;book.value=after}
            return before
        }
        val entriesUnchanged=before.rows===after.rows && before.s.accounts==after.s.accounts
        val removed:List<Tx>
        val dirty:List<Tx>
        if(entriesUnchanged){
            after.s.validateSettings()
            removed=emptyList()
            dirty=emptyList()
        }else{
            val original=before.rows.associateBy{it.id}
            after.validateDelta(original)
            val ids=after.rows.mapTo(HashSet(after.rows.size*2)){it.id}
            removed=before.rows.filter{it.id !in ids}
            dirty=after.rows.filter{original[it.id]!=it}
        }
        after.prepare(before)
        db.runInTransaction {
            if(removed.isNotEmpty())dao.remove(removed)
            if(dirty.isNotEmpty())dao.put(dirty)
            if(before.s.seen!=after.s.seen){
                dao.insertIds((after.s.seen-before.s.seen).map{Processed(it)})
                dao.deleteIds((before.s.seen-after.s.seen).map{Processed(it)})
            }
            if(before.s!=after.s)dao.set(Config(body=json.toJson(after.s.copy(seen=emptySet()))))
        }
        val widgetChanged=book.value?.s?.widget!=after.s.widget
        book.value=after
        if(widgetChanged)runCatching{
            prefs.edit().putString("widget",after.s.widget).apply()
            val wm=AppWidgetManager.getInstance(this)
            Quick().onUpdate(this,wm,wm.getAppWidgetIds(ComponentName(this,Quick::class.java)))
        }
        return after
    }
    fun save(base:Book,next:Book)=launch{update{require(it==base){"Records changed. Please retry."};next}}
}
class Daily(ctx:Context,params:WorkerParameters):Worker(ctx,params){
    override fun doWork():Result {
        val app=applicationContext as Paisa
        return try {
            val book=app.update{it.advance()}
            val day=today()
            if(book.s.reminder && app.prefs.getString("reminded","")!=day){
                val nm=app.getSystemService(NotificationManager::class.java)
                nm.createNotificationChannel(NotificationChannel("daily","Daily entries",NotificationManager.IMPORTANCE_DEFAULT))
                nm.notify(1,Notification.Builder(app,"daily").setSmallIcon(R.drawable.wallet_mono)
                    .setContentTitle("Paisa").setContentText("Review today’s transactions")
                    .setContentIntent(shortcut(app,0)).setAutoCancel(true).build())
                app.prefs.edit().putString("reminded",day).apply()
            }
            app.scheduledBackup(book)
            Result.success()
        } catch(e:Exception){
            app.prefs.edit().putString("workerError","Check schedules and backup access").apply()
            Result.retry()
        }
    }
}
fun shortcut(ctx:Context,i:Int):PendingIntent = PendingIntent.getActivity(ctx,i,
    Intent(ctx,MainActivity::class.java).putExtra("type",types[i]),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
class Quick:AppWidgetProvider(){
    override fun onUpdate(c:Context,m:AppWidgetManager,ids:IntArray){
        val view=RemoteViews(c.packageName,R.layout.quick)
        val tone=(c.applicationContext as Paisa).prefs.getString("widget","Pastel")
        val color=when(tone){"Pastel"->0xff202229;"Ink"->0xff1e292b;"Plum"->0xff814474;"Glass"->0x99133330;else->0xff006857}
        view.setInt(R.id.quickRoot,"setBackgroundColor",color.toInt())
        val colors=listOf(0xffffcbe4,0xffd4f492,0xffbedcff)
        listOf(R.id.b0,R.id.b1,R.id.b2).forEachIndexed{i,id->
            view.setTextColor(id,if(tone=="Pastel")colors[i].toInt() else android.graphics.Color.WHITE)
            view.setOnClickPendingIntent(id,shortcut(c,i))
        }
        m.updateAppWidget(ids,view)
    }
}
