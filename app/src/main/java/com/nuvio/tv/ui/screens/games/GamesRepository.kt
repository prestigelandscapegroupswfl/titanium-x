package com.nuvio.tv.ui.screens.games

import android.content.Context
import android.content.Intent
import android.content.ComponentName
import android.net.Uri
import android.provider.OpenableColumns
import android.util.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

internal enum class GameSystem(val label: String,val repo: String,val core: String) {
 NES("Nintendo Entertainment System","Nintendo_-_Nintendo_Entertainment_System","fceumm"),
 SNES("Super Nintendo","Nintendo_-_Super_Nintendo_Entertainment_System","snes9x"),
 GENESIS("Sega Genesis","Sega_-_Mega_Drive_-_Genesis","genesis_plus_gx"),
 GB("Game Boy","Nintendo_-_Game_Boy","gambatte"),
 GBC("Game Boy Color","Nintendo_-_Game_Boy_Color","gambatte"),
 GBA("Game Boy Advance","Nintendo_-_Game_Boy_Advance","mgba")
}
internal data class GameEntry(val id:String,val name:String,val system:GameSystem,val path:String,val cover:String?=null,val artworkStatus:String="Cover not downloaded")
internal class GamesRepository private constructor(private val context:Context) {
 private val lock=Mutex()
 private val state=MutableStateFlow(readLibrary())
 val games=state.asStateFlow()
 private fun readLibrary():List<GameEntry> = runCatching {
  val array=JSONArray(AtomicFile(File(context.filesDir,"colossus-games.json")).readFully().toString(Charsets.UTF_8))
  (0 until array.length()).map { n-> val j=array.getJSONObject(n);GameEntry(j.getString("id"),j.getString("name"),GameSystem.valueOf(j.getString("system")),j.getString("path"),j.optString("cover").takeIf { it.isNotBlank() },j.optString("artworkStatus","Cover not downloaded")) }
 }.getOrDefault(emptyList())
 private fun writeLibrary(entries:List<GameEntry>) {
  val a=JSONArray();entries.forEach{g->a.put(JSONObject().put("id",g.id).put("name",g.name).put("system",g.system.name).put("path",g.path).put("cover",g.cover.orEmpty()).put("artworkStatus",g.artworkStatus))}
  val f=AtomicFile(File(context.filesDir,"colossus-games.json"));val out=f.startWrite()
  try {out.write(a.toString().toByteArray());f.finishWrite(out)}catch(e:Exception){f.failWrite(out);throw e}
  state.value=entries
 }
 suspend fun importGames(uris:List<Uri>,system:GameSystem,onProgress:(String)->Unit):String=withContext(Dispatchers.IO){
  var imported=0;var failed=0;var skipped=0
  for(uri in uris){
   val name=runCatching {context.contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use { if(it.moveToFirst())it.getString(0) else null }}.getOrNull() ?: "game.rom"
   if(!name.substringAfterLast('.').lowercase().let{it in setOf("nes","sfc","smc","gb","gbc","gba","gen","md","bin","zip","7z","rom")}){failed++;continue}
   if(state.value.any {it.name==name&&it.system==system}){skipped++;continue}
   onProgress("Importing $name")
   val base=context.externalMediaDirs.firstOrNull()
   if(base==null){failed++;continue}
   val dir=File(base,"colossus-roms/${UUID.randomUUID()}");dir.mkdirs()
   val dest=File(dir,File(name).name.replace(Regex("[^a-zA-Z0-9._ ()!-]"),"_"))
   try{
    context.contentResolver.openInputStream(uri)?.use{input->dest.outputStream().use{out->val b=ByteArray(262144);var total=0L;while(true){val count=input.read(b);if(count<0)break;total+=count;require(total<=512L*1024*1024){"ROM exceeds 512 MB test limit"};out.write(b,0,count)}}}?:error("Cannot read ROM")
    lock.withLock{writeLibrary(state.value+GameEntry(UUID.randomUUID().toString(),name,system,dest.absolutePath))};imported++
   }catch(e:Exception){dir.deleteRecursively();failed++}
  }
  "$imported imported · $skipped already present · $failed failed"
 }
 private fun fetch(url:String,maxBytes:Int):ByteArray {
  require(url.startsWith("https://api.github.com/repos/libretro-thumbnails/")||url.startsWith("https://raw.githubusercontent.com/libretro-thumbnails/"))
  val connection=URL(url).openConnection() as HttpURLConnection
  connection.connectTimeout=15000;connection.readTimeout=25000;connection.setRequestProperty("User-Agent","Colossus-Alpha/0.1");connection.instanceFollowRedirects=false
  try {val code=connection.responseCode;if(code==403||code==429)error("Artwork server limit reached; try again later");check(code==200){"Artwork request failed: HTTP $code"};return connection.inputStream.use{input->java.io.ByteArrayOutputStream().use{out->val b=ByteArray(16384);while(true){val n=input.read(b);if(n<0)break;check(out.size()+n<=maxBytes){"Artwork response exceeds size limit"};out.write(b,0,n)};out.toByteArray()}}}finally{connection.disconnect()}
 }
 private fun coverNames(system:GameSystem):List<String> {
  val cache=File(context.cacheDir,"covers-${system.name}.json")
  val bytes=if(cache.exists()&&System.currentTimeMillis()-cache.lastModified()<7L*86400000)cache.readBytes() else fetch("https://api.github.com/repos/libretro-thumbnails/${system.repo}/git/trees/master?recursive=1",20*1024*1024).also{cache.writeBytes(it)}
  val root=JSONObject(bytes.toString(Charsets.UTF_8));check(!root.optBoolean("truncated")){"Artwork listing is incomplete"};val tree=root.getJSONArray("tree")
  return (0 until tree.length()).map{tree.getJSONObject(it).optString("path")}.filter{it.startsWith("Named_Boxarts/")&&it.endsWith(".png",true)}.map{it.substringAfter('/')}
 }
 suspend fun downloadCovers(onProgress:(String)->Unit,paused:()->Boolean):String=withContext(Dispatchers.IO){
  val index=mutableMapOf<GameSystem,List<String>>();var downloaded=0;var missing=0;var cached=0
  for(game in state.value.toList()){
   if(paused())return@withContext "Paused. Tap Download Covers to resume."
   if(game.cover!=null&&File(game.cover).isFile){cached++;continue}
   onProgress("Finding cover: ${game.name}")
   val names=index.getOrPut(game.system){coverNames(game.system)}
   val match=CoverMatcher.find(game.name,names)
   if(match==null){missing++;update(game.copy(artworkStatus="No matching cover found"));continue}
   val fileName=URLEncoder.encode(match,"UTF-8").replace("+","%20")
   val bytes=fetch("https://raw.githubusercontent.com/libretro-thumbnails/${game.system.repo}/master/Named_Boxarts/$fileName",12*1024*1024)
   if(paused())return@withContext "Paused. Tap Download Covers to resume."
   val options=android.graphics.BitmapFactory.Options().apply{inJustDecodeBounds=true};android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.size,options)
   check(options.outWidth>0&&options.outHeight>0){"Downloaded cover is not a valid image"}
   val dir=File(File(game.path).parentFile,"artwork");dir.mkdirs();val image=File(dir,"cover.png");val temp=File(dir,"cover.part");temp.writeBytes(bytes);check(temp.renameTo(image)){"Could not save artwork"}
   update(game.copy(cover=image.absolutePath,artworkStatus="Libretro · ${match.removeSuffix(".png")}"));downloaded++
  }
  "$downloaded covers saved · $cached already saved · $missing unmatched"
 }
 private suspend fun update(game:GameEntry){lock.withLock {writeLibrary(state.value.map{if(it.id==game.id)game else it})}}
 suspend fun remove(game:GameEntry)=withContext(Dispatchers.IO){lock.withLock {writeLibrary(state.value.filterNot{it.id==game.id});File(game.path).parentFile?.deleteRecursively()}}
 fun launch(game:GameEntry):String {
  if(!File(game.path).isFile)return "ROM copy missing. Import it again."
  val pm=context.packageManager
  val pkg=listOf("com.retroarch.aarch64","com.retroarch","com.retroarch.ra32").firstOrNull{runCatching{pm.getApplicationInfo(it,0)}.isSuccess}?:return "RetroArch is not installed. Install it and its ${game.system.core} core first."
  val info=pm.getApplicationInfo(pkg,0)
  val intent=Intent().setComponent(ComponentName(pkg,"com.retroarch.browser.retroactivity.RetroActivityFuture")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("ROM",game.path).putExtra("LIBRETRO","${info.dataDir}/cores/${game.system.core}_libretro_android.so").putExtra("QUITFOCUS",true)
  return try{context.startActivity(intent);"Launch sent to RetroArch. Its matching core and file access are required."}catch(e:Exception){"RetroArch rejected the launch (${e.javaClass.simpleName})."}
 }
 companion object {@Volatile private var instance:GamesRepository?=null;fun get(context:Context):GamesRepository=instance?:synchronized(this){instance?:GamesRepository(context.applicationContext).also{instance=it}}}
}
