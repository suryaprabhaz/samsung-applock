package com.rizz.rock

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.*
import java.util.Locale

@Composable fun UpdateScreen(vm:Updates,install:()->Unit) {
    LaunchedEffect(vm) { vm.recover() }
    val release=vm.release
    Column(verticalArrangement=Arrangement.spacedBy(16.dp)){
        Panel {
            Text("rock "+BuildConfig.VERSION_NAME,style=MaterialTheme.typography.titleLarge)
            Text(vm.status,color=tone.onSurfaceVariant)
            vm.progress?.let {amount->
                LinearProgressIndicator(progress={amount},modifier=Modifier.fillMaxWidth())
                Text("${(amount*100).toInt()}%")
            }
            if(release!=null) {
                Text(release.tag+"   •   "+String.format(Locale.ROOT,"%.1f MB",release.size/1e6),style=MaterialTheme.typography.titleMedium)
                if(release.name.endsWith("-debug.apk"))Text("Debug-signed preview",style=MaterialTheme.typography.bodyMedium)
                if(!vm.incompatible) Button(if(vm.ready)install else ({vm.download()}),Modifier.fillMaxWidth(),enabled=!vm.working){
                    Text(if(vm.ready)"Install update" else "Download update")
                }
                if(vm.automatic) {
                    TextButton({vm.dismiss(true)}) {Text("Skip this version")}
                }
                Text(release.notes,style=MaterialTheme.typography.bodyMedium,color=tone.onSurfaceVariant)
            }
            TextButton({vm.check(true)},enabled=!vm.working){Text("Check for updates")}
        }
        Panel {
            Toggle("Automatic checks","Hourly while rock is unlocked",vm.automatic,!vm.working){vm.options(auto=it)}
            Toggle("Include previews","Show GitHub prereleases",vm.previews,!vm.working){vm.options(beta=it)}
            Toggle("Auto-download","Uses Wi-Fi or mobile data",vm.downloadAuto,!vm.working && vm.automatic){vm.options(download=it)}
        }
        Text("Only GitHub is contacted. rock checks the file checksum, package, version and signing certificate before asking Android to install. You confirm every installation.",
            style=MaterialTheme.typography.bodyMedium,color=tone.onSurfaceVariant)
    }
}
