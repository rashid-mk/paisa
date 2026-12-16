package dev.paisa
import java.io.*
import java.util.zip.*
import java.security.*
import javax.crypto.*
import javax.crypto.spec.*
import android.net.Uri
import android.security.keystore.*
import android.util.Base64

private val rng=SecureRandom()
fun random(n:Int)=ByteArray(n).also(rng::nextBytes)
fun derive(pass:String,salt:ByteArray):ByteArray =
    SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(pass.toCharArray(),salt,600000,256)).encoded
fun ByteArray.encode():String=Base64.encodeToString(this,Base64.NO_WRAP)
fun String.decode():ByteArray=Base64.decode(this,Base64.NO_WRAP)
fun Paisa.pin(value:String){
    val salt=random(16)
    prefs.edit().putString("pin",if(value.isEmpty()) "" else (salt+derive(value,salt)).encode()).commit()
}
fun Paisa.verify(value:String):Boolean {
    val stored=prefs.getString("pin","")!!.decode()
    return MessageDigest.isEqual(stored.drop(16).toByteArray(),derive(value,stored.copyOf(16)))
}
private fun deviceKey():Key {
    val store=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
    return store.getKey("schedule",null)?:KeyGenerator.getInstance("AES","AndroidKeyStore").run{
        init(KeyGenParameterSpec.Builder("schedule",KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes("GCM").setEncryptionPaddings("NoPadding").build())
        generateKey()
    }
}
fun Paisa.schedule(uri:Uri,pass:String){
    require(pass.length>=10)
    contentResolver.takePersistableUriPermission(uri,android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
    val c=Cipher.getInstance("AES/GCM/NoPadding")
    c.init(Cipher.ENCRYPT_MODE,deviceKey())
    prefs.edit().putString("dest",uri.toString()).putString("secret",(c.iv+c.doFinal(pass.toByteArray())).encode())
        .remove("last").commit()
    scheduledBackup(update{it})
}
@Synchronized fun Paisa.scheduledBackup(b:Book){
    val uri=Uri.parse(prefs.getString("dest",null)?:return)
    if(prefs.getString("last","")==today())return
    val data=prefs.getString("secret","")!!.decode()
    val c=Cipher.getInstance("AES/GCM/NoPadding")
    c.init(Cipher.DECRYPT_MODE,deviceKey(),GCMParameterSpec(128,data.copyOf(12)))
    val pass=String(c.doFinal(data,12,data.size-12))
    val tmp=File.createTempFile("backup",".tmp",cacheDir)
    try{
        archive(b,pass,tmp.outputStream())
        requireNotNull(contentResolver.openOutputStream(uri,"wt")).use{out->tmp.inputStream().use{it.copyTo(out)}}
        prefs.edit().putString("last",today()).remove("workerError").commit()
    }finally{tmp.delete()}
}
fun Book.photos()=(rows+s.templates+s.rules.map{it.item}).map{it.receipt}.filter{it.isNotEmpty()}.toSet()
private val header="PAISA002".toByteArray()
private const val CHUNK=256*1024
// Every archive gets a new derived key. Bind each frame to its position and final flag.
private fun frame(key:SecretKeySpec,index:Long,last:Boolean,mode:Int):Cipher{
    val nonce=java.nio.ByteBuffer.allocate(12).putLong(index).putInt(if(last)1 else 0).array()
    return Cipher.getInstance("AES/GCM/NoPadding").apply{
        init(mode,key,GCMParameterSpec(128,nonce))
        updateAAD(header)
    }
}
fun seal(pass:String,out:OutputStream,write:(OutputStream)->Unit){
    require(pass.length>=10){"Use at least 10 characters"}
    val salt=random(16)
    val key=SecretKeySpec(derive(pass,salt),"AES")
    val target=DataOutputStream(out)
    target.write(header+salt)
    val sink=object:OutputStream(){
        val buf=ByteArray(CHUNK)
        var used=0
        var index=0L
        fun emit(last:Boolean){
            val encrypted=frame(key,index++,last,Cipher.ENCRYPT_MODE).doFinal(buf,0,used)
            target.writeInt(encrypted.size)
            target.write(encrypted)
            used=0
        }
        override fun write(b:Int){buf[used++]=b.toByte();if(used==CHUNK)emit(false)}
        override fun write(bytes:ByteArray,off:Int,len:Int){
            var offset=off
            while(offset<off+len){
                val n=minOf(CHUNK-used,off+len-offset)
                bytes.copyInto(buf,used,offset,offset+n)
                offset+=n;used+=n
                if(used==CHUNK)emit(false)
            }
        }
    }
    write(sink)
    sink.emit(true)
    target.flush()
}
fun unseal(input:InputStream,pass:String,out:OutputStream){
    val src=DataInputStream(input)
    require(ByteArray(header.size).also{src.readFully(it)}.contentEquals(header)){"Choose a Paisa backup"}
    val salt=ByteArray(16).also{src.readFully(it)}
    val key=SecretKeySpec(derive(pass,salt),"AES")
    var index=0L
    while(true){
        val size=src.readInt()
        require(size in 16..CHUNK+16)
        val last=size<CHUNK+16
        val bytes=ByteArray(size).also{src.readFully(it)}
        out.write(frame(key,index++,last,Cipher.DECRYPT_MODE).doFinal(bytes))
        if(last){require(src.read()==-1);return}
    }
}
fun Paisa.archive(b:Book,pass:String,out:OutputStream){
    out.use{seal(pass,it){encrypted->
        ZipOutputStream(encrypted).use{zip->
            zip.putNextEntry(ZipEntry("book.json"))
            val writer=OutputStreamWriter(zip)
            json.toJson(b,writer);writer.flush();zip.closeEntry()
            b.photos().forEach{name->
                zip.putNextEntry(ZipEntry(name))
                photo(name).inputStream().use{it.copyTo(zip)}
                zip.closeEntry()
            }
        }
    }}
}
fun InputStream.limited(max:Int):ByteArray{
    val buf=ByteArray(8192)
    val out=ByteArrayOutputStream()
    while(true){
        val n=read(buf)
        if(n<0)break
        require(out.size()+n<=max){"File exceeds size limit"}
        out.write(buf,0,n)
    }
    return out.toByteArray()
}
fun Paisa.restore(input:InputStream,pass:String):Book {
    val tmp=File.createTempFile("restore",".zip",cacheDir)
    try{
        input.use{tmp.outputStream().use{out->unseal(input,pass,out)}}
        return readBackup(tmp)
    }finally{tmp.delete()}
}
private fun Paisa.readBackup(tmp:File):Book{
    ZipInputStream(tmp.inputStream()).use{z->
        require(z.nextEntry.name=="book.json")
        val b=json.fromJson(z.bufferedReader(),Book::class.java)
        b.validate()
        val mapping=b.photos().associateWith{uid()}
        repeat(mapping.size){
            val dest=mapping.getValue(z.nextEntry.name)
            photo(dest).writeBytes(z.limited(10*1024*1024))
        }
        require(mapping.values.all{photo(it).exists()})
        fun fix(t:Tx)=t.copy(receipt=mapping[t.receipt]?:"")
        return Book(b.s.copy(templates=b.s.templates.map(::fix),rules=b.s.rules.map{it.copy(item=fix(it.item))}),b.rows.map(::fix))
    }
}
