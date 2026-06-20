package com.tfdev.easyfamilykata.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import com.tfdev.easyfamilykata.chat.ChatMessage as ModelChatMessage
import com.tfdev.easyfamilykata.chat.Sender
import com.tfdev.easyfamilykata.chat.ChatViewModel
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack

// Colors based on the screenshot
private val PrimaryBlue = Color(0xFF1D70F1) // Brighter blue from the icon
private val HeaderBlue = Color(0xFF004E7A)
private val ScreenBackground = Color(0xFFF8FAFC)
private val ChipBorder = Color(0xFFE2E8F0)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AIAssistantScreen(
    onNavigateBack: () -> Unit,
    chatViewModel: ChatViewModel
) {
    // Observe ViewModel state
    val messages by chatViewModel.messages.collectAsState()
    val isAiTyping by chatViewModel.isTyping.collectAsState()
    val isConnected by chatViewModel.isConnected.collectAsState()
    val error by chatViewModel.error.collectAsState()

    val inputState = rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // Connect when screen appears and disconnect when disposed
    LaunchedEffect(Unit) {
        chatViewModel.connect()
    }
    DisposableEffect(Unit) {
        onDispose {
            chatViewModel.disconnect()
        }
    }

    // Auto-scroll when messages change
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val primaryBlue = Color(0xFF004e7a)
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "FamFin AI Assistant",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = Color.White
                        )
                        Text(
                            text = if (isConnected) "Connected" else "Connecting...",
                            fontSize = 12.sp,
                            color = if (isConnected) Color(0xFF1F8A3A) else Color.LightGray
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { onNavigateBack() }) {
                        Icon(
                            imageVector = Icons.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = primaryBlue
                ),
                scrollBehavior = scrollBehavior
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(ScreenBackground)
                .padding(paddingValues)
                .statusBarsPadding()
                .imePadding()
        ) {

            HorizontalDivider(thickness = 0.5.dp, color = Color.LightGray.copy(alpha = 0.5f))

            // Error banner / snackbar
            if (!error.isNullOrBlank()) {
                LaunchedEffect(error) {
                    snackbarHostState.showSnackbar(error ?: "")
                }
            }

            // --- Chat Content ---
            Box(modifier = Modifier.weight(1f)) {
                if (messages.isEmpty()) {
                    // Empty State / Welcome View
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("💬", fontSize = 64.sp, color = Color.LightGray)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Start a Conversation",
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp,
                            color = HeaderBlue
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Ask me anything about budgeting, savings, investments, or financial planning for your family",
                            textAlign = TextAlign.Center,
                            fontSize = 16.sp,
                            color = Color.Gray,
                            lineHeight = 22.sp
                        )
                        Spacer(modifier = Modifier.height(32.dp))

                        // Suggestion Chips
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            maxItemsInEachRow = 2
                        ) {
                            SuggestionChip(label = "💰 Savings tips") { chatViewModel.sendUserMessage("Give me some savings tips") }
                            SuggestionChip(label = "📈 Investment advice") { chatViewModel.sendUserMessage("What is some good investment advice?") }
                            SuggestionChip(label = "📊 Budget help") { chatViewModel.sendUserMessage("Help me with my budget") }
                        }
                    }
                } else {
                    // Message List
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(messages) { msg ->
                            ChatBubble(message = msg)
                        }

                        if (isAiTyping) {
                            item {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                                    Text("AI is typing...", color = Color.Gray, modifier = Modifier.padding(start = 8.dp))
                                }
                            }
                        }
                    }
                }
            }

            // --- Input Area ---
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .border(1.dp, PrimaryBlue, RoundedCornerShape(28.dp))
                        .background(Color.White, RoundedCornerShape(28.dp))
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicTextField(
                        value = inputState.value,
                        onValueChange = { inputState.value = it },
                        modifier = Modifier.weight(1f),
                        textStyle = TextStyle(fontSize = 16.sp),
                        decorationBox = { innerTextField ->
                            if (inputState.value.isEmpty()) {
                                Text("Type a message...", color = Color.Gray)
                            }
                            innerTextField()
                        }
                    )

                    IconButton(
                        onClick = {
                            val text = inputState.value.trim()
                            if (text.isNotEmpty()) {
                                chatViewModel.sendUserMessage(text)
                                inputState.value = ""
                                coroutineScope.launch {
                                    // give a small delay to allow UI to reflect typing state
                                    delay(50)
                                    listState.animateScrollToItem(messages.size)
                                }
                            }
                        },
                        modifier = Modifier
                            .size(40.dp)
                            .background(HeaderBlue, CircleShape)
                    ) {
                        Text(
                            text = "➤",
                            color = Color.White,
                            fontSize = 16.sp,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    }
                }
            }

            // Snackbar host
            SnackbarHost(hostState = snackbarHostState, modifier = Modifier.padding(8.dp))
        }
    }
}

@Composable
fun SuggestionChip(label: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .border(width = 1.dp, color = ChipBorder, shape = RoundedCornerShape(20.dp))
            .clickable { onClick() }
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun ChatBubble(message: ModelChatMessage) {
    val isUser = message.sender == Sender.USER
    val alignment = if (isUser) Alignment.End else Alignment.Start
    val bg = if (isUser) HeaderBlue else Color(0xFFE9EDF1)
    val txt = if (isUser) Color.White else Color.Black

    val time = remember(message.timestamp) {
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(message.timestamp))
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment
    ) {
        Box(
            modifier = Modifier
                .clip(
                    RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = if (isUser) 16.dp else 0.dp,
                        bottomEnd = if (isUser) 0.dp else 16.dp
                    )
                )
                .background(bg)
                .padding(12.dp)
        ) {
            Text(text = message.text, color = txt, fontSize = 15.sp)
        }
        Text(
            text = time,
            fontSize = 10.sp,
            color = Color.Gray,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}