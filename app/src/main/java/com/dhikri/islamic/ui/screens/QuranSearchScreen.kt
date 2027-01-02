package com.dhikri.islamic.ui.screens

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dhikri.islamic.ui.components.DhikriCompactTopBar

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dhikri.islamic.ui.viewmodel.DhikriViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuranSearchScreen(
    viewModel: DhikriViewModel,
    onBack: () -> Unit,
    onOpenPage: (Int, Int, Int) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var searchInTafsir by rememberSaveable { mutableStateOf(false) }
    val ayahResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val tafsirResults by viewModel.tafsirSearchResults.collectAsStateWithLifecycle()
    val surahs by viewModel.surahs.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            DhikriCompactTopBar(title = "البحث في القرآن والتفسير", onBack = onBack)
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    if (searchInTafsir) viewModel.searchTafsir(it) else viewModel.searchQuran(it)
                },
                label = { Text(if (searchInTafsir) "ابحث داخل التفسير..." else "ابحث عن كلمة أو آية (بدون تشكيل)...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !searchInTafsir,
                    onClick = {
                        searchInTafsir = false
                        viewModel.searchQuran(query)
                    },
                    label = { Text("آيات القرآن") }
                )
                FilterChip(
                    selected = searchInTafsir,
                    onClick = {
                        searchInTafsir = true
                        viewModel.searchTafsir(query)
                    },
                    label = { Text("التفسير المحمّل") }
                )
            }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!searchInTafsir) {
                    items(ayahResults, key = { it.id }) { ayah ->
                        val sName = surahs.firstOrNull { it.id == ayah.surahId }?.nameArabic ?: "${ayah.surahId}"
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { onOpenPage(ayah.pageNumber, ayah.surahId, ayah.ayahNumber) },
                            border=androidx.compose.foundation.BorderStroke(1.dp,com.dhikri.islamic.ui.theme.SoftGold),shape = RoundedCornerShape(17.dp)
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("سورة $sName — آية ${ayah.ayahNumber} (ص ${ayah.pageNumber})", color = MaterialTheme.colorScheme.primary)
                                Text(ayah.textHafsV20,fontFamily=com.dhikri.islamic.ui.theme.HafsFontFamily,style=MaterialTheme.typography.headlineSmall)
                            }
                        }
                    }
                } else {
                    items(tafsirResults, key = { it.id }) { entry ->
                        val sName = surahs.firstOrNull { it.id == entry.surahId }?.nameArabic ?: "${entry.surahId}"
                        Card(modifier = Modifier.fillMaxWidth(), border=androidx.compose.foundation.BorderStroke(1.dp,com.dhikri.islamic.ui.theme.SoftGold),shape = RoundedCornerShape(17.dp)) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("سورة $sName — آية ${entry.ayahNumber} (${entry.bookKey})", color = MaterialTheme.colorScheme.primary)
                                Text(entry.textContent, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}
