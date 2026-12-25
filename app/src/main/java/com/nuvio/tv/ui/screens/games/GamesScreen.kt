package com.nuvio.tv.ui.screens.games

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import java.io.File

/** A native destination inside Alpha's existing NavHost, using the same app process. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GamesScreen() {
 val context=LocalContext.current
 val repo=remember { GamesRepository.get(context) }
 val games by repo.games.collectAsState()
 val scope=rememberCoroutineScope()
 var system by remember { mutableStateOf(GameSystem.NES) }
 var status by remember { mutableStateOf("Import your games, then tap Download Covers. No artwork account needed.") }
 var busy by remember { mutableStateOf(false) }
 var paused by remember { mutableStateOf(false) }
 var deleteTarget by remember { mutableStateOf<GameEntry?>(null) }
 fun play(game:GameEntry) {
  val message=repo.launch(game)
  status=message
  android.widget.Toast.makeText(context,message,android.widget.Toast.LENGTH_LONG).show()
 }
 val focus=remember { FocusRequester() }
 val importLauncher=rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()){uris->
  if(uris.isNotEmpty()&&!busy){busy=true;val selected=system;scope.launch{try{status=repo.importGames(uris,selected){msg->scope.launch{status=msg}}}catch(e:Exception){status="Import failed. Check file access."}finally{busy=false}}}
 }
 LaunchedEffect(Unit){runCatching{focus.requestFocus()}}
 LazyColumn(modifier=Modifier.fillMaxSize().background(Color(0xFF080B18)),contentPadding=PaddingValues(24.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
  item {
   Text("COLOSSUS / GAMES",style=MaterialTheme.typography.headlineMedium,color=Color(0xFF44DDFF))
   Text("Your console library",style=MaterialTheme.typography.titleLarge,color=Color.White)
   Text("Movies, series and Live TV stay in Alpha's existing sections. Games launch through installed RetroArch cores.",color=Color(0xFFBBC3DE))
   Button(onClick={system=GameSystem.entries[(system.ordinal+1)%GameSystem.entries.size]},enabled=!busy,modifier=Modifier.focusRequester(focus)){Text("Console: ${system.label} · Change")}
   Button(onClick={importLauncher.launch(arrayOf("*/*"))},enabled=!busy){Text("Import ROM files")}
   Button(enabled=!busy&&games.isNotEmpty(),onClick={busy=true;paused=false;scope.launch{try{status=repo.downloadCovers({msg->scope.launch{status=msg}},{paused})}catch(e:Exception){status=e.message?:"Cover download failed. Retry later."}finally{busy=false}}}){Text("Download Covers")}
   if(busy){Button(onClick={paused=true}){Text("Pause after current request")};LinearProgressIndicator(modifier=Modifier.fillMaxWidth())}
   Text(status,color=Color(0xFF70E5FF))
   Text("Artwork: Libretro thumbnail contributors · covers are matched by filename and saved offline.",color=Color(0xFF97A0BA),style=MaterialTheme.typography.bodySmall)
   Text("RetroArch needs the matching core and file access. If it cannot launch, an error appears here.",color=Color(0xFF97A0BA),style=MaterialTheme.typography.bodySmall)
  }
  if(games.isEmpty())item{Text("No games imported. Choose a console above, then import its ROMs.",color=Color.White)}
  items(games,key={it.id}){game->
   Card(onClick={play(game)},modifier=Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=Color(0xFF171B2D))){
    Row(Modifier.padding(16.dp),horizontalArrangement=Arrangement.spacedBy(16.dp)){
     if(game.cover!=null)AsyncImage(model=File(game.cover),contentDescription="Cover for ${game.name}",modifier=Modifier.width(110.dp).height(150.dp),contentScale=ContentScale.Fit)
     Column(Modifier.weight(1f)){
      Text(game.name,color=Color.White,style=MaterialTheme.typography.titleMedium)
      Text(game.system.label,color=Color(0xFF55DFFF))
      Text(game.artworkStatus,color=Color(0xFFAEB7CF),style=MaterialTheme.typography.bodySmall)
      Button(onClick={play(game)}){Text("Play in RetroArch")}
      TextButton(enabled=!busy,onClick={deleteTarget=game}){Text("Remove imported copy")}
     }
    }
   }
  }
 }
 deleteTarget?.let {game->AlertDialog(onDismissRequest={deleteTarget=null},title={Text("Remove imported game?")},text={Text("This removes the imported ROM copy and its artwork. Your original file stays untouched.")},confirmButton={TextButton(onClick={deleteTarget=null;busy=true;scope.launch{try{repo.remove(game)}catch(e:Exception){status="Could not remove imported copy."}finally{busy=false}}}){Text("Remove")}},dismissButton={TextButton(onClick={deleteTarget=null}){Text("Cancel")}})}
}
