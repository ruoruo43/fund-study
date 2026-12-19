package app.lumos.fund

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun NoteEditor(vm: StudyModel, id: String, close: () -> Unit) {
    val original = vm.notes.entries[id].orEmpty()
    var text by rememberSaveable(id) { mutableStateOf(original) }
    var discard by rememberSaveable(id) { mutableStateOf(false) }
    var erase by rememberSaveable(id) { mutableStateOf(false) }
    fun leave() {
        if (text == original) close() else discard = true
    }
    fun save() {
        if (text.isBlank() && original.isNotEmpty()) erase = true
        else {
            vm.notes.save(id, text)
            close()
        }
    }
    AlertDialog(
        onDismissRequest = { leave() },
        title = { Heading("我的笔记", 20) },
        text = {
            Column(Modifier.imePadding().verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    text, { text = it.take(3000) }, minLines = 3, maxLines = 10,
                    placeholder = { Text("写下理解、口诀或容易混淆的地方") }
                )
                Hint("仅保存在本机 · ${text.length} / 3000", Modifier.padding(top = 6.dp))
            }
        },
        confirmButton = { TextButton(onClick = { save() }) { Text("保存") } },
        dismissButton = { TextButton(onClick = { leave() }) { Text("取消") } }
    )
    if (discard || erase) {
        fun keepEditing() { discard = false; erase = false }
        AlertDialog(
            onDismissRequest = { keepEditing() },
            title = { Heading(if (erase) "删除这条笔记？" else "放弃未保存的修改？", 19) },
            confirmButton = {
                TextButton(onClick = {
                    if (erase) vm.notes.save(id, "")
                    close()
                }) { Text(if (erase) "删除笔记" else "放弃修改", color = Coral) }
            },
            dismissButton = { TextButton(onClick = { keepEditing() }) { Text("继续编辑") } }
        )
    }
}

@Composable fun NoteAction(vm:StudyModel,id:String){
    var show by rememberSaveable(id){mutableStateOf(false)}
    IconButton({show=true}){Icon(StudyIcons.pencilLine,"笔记",tint=if(id in vm.notes.entries)Pine else Ink,modifier=Modifier.size(21.dp))}
    if(show)NoteEditor(vm,id){show=false}
}
@Composable
fun MyNote(vm: StudyModel, id: String) {
    val note = vm.notes.entries[id] ?: return
    var editing by rememberSaveable(id) { mutableStateOf(false) }
    StudyPanel(shade = cream) {
        Column(Modifier.fillMaxWidth().padding(start = 15.dp, end = 10.dp, bottom = 13.dp, top = 4.dp)) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Icon(StudyIcons.notebookPen, null, Modifier.size(18.dp), tint = Amber)
                Spacer(Modifier.width(7.dp))
                Text("我的笔记", Modifier.weight(1f), fontWeight = FontWeight.SemiBold, color = Amber)
                Tool(StudyIcons.pencilLine, "修改笔记", Amber) { editing = true }
            }
            SelectionContainer {
                Text(note, Modifier.padding(end = 5.dp), fontSize = vm.readingSize.sp, lineHeight = readingLine(vm.readingSize))
            }
        }
    }
    if (editing) NoteEditor(vm, id) { editing = false }
}
