package com.arshaq.buzzmein

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telecom.VideoProfile
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arshaq.buzzmein.ui.Avatar
import com.arshaq.buzzmein.ui.BuzzerBadge
import com.arshaq.buzzmein.ui.theme.AnswerGreen
import com.arshaq.buzzmein.data.CallerInfo
import com.arshaq.buzzmein.ui.theme.BuzzMeInTheme
import com.arshaq.buzzmein.ui.theme.DeclineRed
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Ringing / in-call screen for every call that is not auto-handled.
 *
 * Modern UI: slide-to-answer (drag right to answer, left to decline, tap
 * targets as fallback), buzzer badge when the caller matches a rule, and an
 * "Answer & unlock" shortcut for buzzer calls that ring through (outside
 * their window, auto-answer off, or another call in progress). Auto-handled
 * buzzes never reach this screen — CallService/AutoAnswerer behavior is
 * unchanged, so there is deliberately no fake auto-answer countdown here:
 * a matched call that rings through says so and offers manual unlock.
 */
class InCallActivity : ComponentActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private var shownAccountPickerFor: Call? = null
    private var tick by mutableIntStateOf(0)
    private var accountChoices by mutableStateOf<List<Pair<PhoneAccountHandle, String>>?>(null)
    private var accountCall: Call? = null

    private val listener = CallManager.Listener { tick++ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        handleIntent(intent)
        setContent {
            BuzzMeInTheme(darkTheme = true) {
                CallScreen(
                    onPickAccount = { call -> pickAccount(call) },
                    accountChoices = accountChoices,
                    onAccountChosen = { handle ->
                        accountCall?.phoneAccountSelected(handle, false)
                        accountChoices = null
                        accountCall = null
                    },
                    onAccountCancelled = {
                        accountCall?.disconnect()
                        accountChoices = null
                        accountCall = null
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        CallManager.addListener(listener)
        tick++
    }

    override fun onStop() {
        CallManager.removeListener(listener)
        super.onStop()
    }

    private fun handleIntent(intent: Intent) {
        if (ACTION_ANSWER == intent.action) {
            val call = CallManager.primary()
            if (call != null && CallManager.state(call) == Call.STATE_RINGING) {
                call.answer(VideoProfile.STATE_AUDIO_ONLY)
            }
        }
    }

    /** Dual-SIM phones with no default SIM ask the dialer which SIM to use. */
    private fun pickAccount(call: Call) {
        if (shownAccountPickerFor == call) return
        shownAccountPickerFor = call
        if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            call.disconnect()
            return
        }
        val tm = getSystemService(TelecomManager::class.java) ?: return
        val handles = tm.callCapablePhoneAccounts
        accountCall = call
        accountChoices = handles.map { h ->
            h to (tm.getPhoneAccount(h)?.label?.toString() ?: h.id)
        }
    }

    /** Manual unlock: answer, mute, wait, send the rule's keys, hang up —
     *  the same sequence AutoAnswerer runs, but only on explicit tap. */
    private fun answerAndUnlock(call: Call, rule: Rule) {
        call.answer(VideoProfile.STATE_AUDIO_ONLY)
        handler.postDelayed({
            if (CallManager.state(call) != Call.STATE_ACTIVE) return@postDelayed
            CallManager.service?.setMuted(true)
            var t = rule.dtmfDelayMs.toLong()
            for (key in rule.digits) {
                when {
                    key == ',' -> t += 1000
                    key in "0123456789*#" -> {
                        handler.postDelayed({ call.playDtmfTone(key) }, t)
                        t += 300
                        handler.postDelayed({ call.stopDtmfTone() }, t)
                        t += 300
                    }
                }
            }
            handler.postDelayed({
                Store.log(this, "Let in via ${rule.label} (manual unlock, sent ${rule.digits})")
                Notifications.letIn(this, rule)
            }, t)
            handler.postDelayed({ call.disconnect() }, t + rule.hangupDelayMs)
        }, 600)
    }

    @Composable
    private fun CallScreen(
        onPickAccount: (Call) -> Unit,
        accountChoices: List<Pair<PhoneAccountHandle, String>>?,
        onAccountChosen: (PhoneAccountHandle) -> Unit,
        onAccountCancelled: () -> Unit,
    ) {
        // Read the change tick HERE so this scope recomposes on every CallManager
        // change. (Reading it only in the parent, or passing it as an unused
        // parameter, lets the Compose compiler skip this function and the screen
        // goes stale — e.g. stuck on "Incoming call" after answering.)
        @Suppress("UNUSED_VARIABLE") val changeTick = tick
        val call = CallManager.primary()
        var ended by remember { mutableStateOf(false) }

        LaunchedEffect(call) {
            if (call == null) {
                ended = true
                delay(800)
                if (CallManager.primary() == null) finishAndRemoveTask()
            } else {
                ended = false
            }
        }

        val state = call?.let { CallManager.state(it) } ?: Call.STATE_DISCONNECTED
        val name = call?.let { CallManager.displayName(it) } ?: ""
        val number = call?.let { CallManager.number(it) } ?: ""
        val rule = remember(number) {
            if (number.isEmpty()) null else CallActions.ruleForNumber(this@InCallActivity, number)
        }
        // Offline caller ID (location + call history), loaded off the main thread.
        val callerInfo by produceState<CallerInfo.Info?>(null, number) {
            value = if (number.isEmpty()) null else CallerInfo.lookup(this@InCallActivity, number)
        }
        // Saved contacts already show a name; location is for everyone else.
        val isSavedContact = call?.details?.let { d ->
            if (Build.VERSION.SDK_INT >= 30) !d.contactDisplayName.isNullOrBlank() else name != number
        } == true
        val autoMatch = remember(number, state) {
            if (number.isEmpty()) null else Store.match(this@InCallActivity, number)
        }

        LaunchedEffect(call, state) {
            if (call != null && state == Call.STATE_SELECT_PHONE_ACCOUNT) onPickAccount(call)
        }

        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF1A1408), Color(0xFF0E1116), Color(0xFF0E1116))
                    )
                )
                .padding(horizontal = 28.dp),
        ) {
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(84.dp))
                if (rule != null && !ended) {
                    BuzzerBadge(rule.label)
                    Spacer(Modifier.height(20.dp))
                }
                if (name.isNotEmpty()) Avatar(name, size = 104.dp)
                Spacer(Modifier.height(22.dp))
                Text(
                    name,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFF2EDE3),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    statusText(call, state, ended),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color(0xFF9AA7B8),
                )
                callerInfo?.let { info ->
                    if (!isSavedContact && info.location != null && !ended) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            info.location,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFCFC6B8),
                        )
                    }
                    if (state == Call.STATE_RINGING && info.history != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            info.history,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF9AA7B8),
                        )
                    }
                }
                if (state == Call.STATE_ACTIVE && call != null) {
                    Spacer(Modifier.height(8.dp))
                    CallTimer(call.details.connectTimeMillis)
                }
                if (state == Call.STATE_RINGING && rule != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        when {
                            autoMatch != null ->
                                "Buzzer rule matched · unlock presses ${rule.digits}"
                            !Store.isArmed(this@InCallActivity) ->
                                "Auto-answer is off · unlock presses ${rule.digits}"
                            !rule.enabled ->
                                "This buzzer rule is off · unlock presses ${rule.digits}"
                            else ->
                                "Outside its window (${rule.describeWindow()}) · " +
                                    "unlock presses ${rule.digits}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                Spacer(Modifier.weight(1f))

                when {
                    ended || call == null -> Unit
                    state == Call.STATE_RINGING -> {
                        if (rule != null) {
                            Button(
                                onClick = { answerAndUnlock(call, rule) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp),
                                shape = RoundedCornerShape(50),
                            ) {
                                Icon(Icons.Filled.LockOpen, contentDescription = null)
                                Spacer(Modifier.size(8.dp))
                                Text("Answer & unlock", fontSize = 17.sp)
                            }
                            Spacer(Modifier.height(18.dp))
                        }
                        SlideToAnswer(
                            onAnswer = { call.answer(VideoProfile.STATE_AUDIO_ONLY) },
                            onDecline = { call.reject(false, null) },
                        )
                    }
                    else -> InCallControls(call, state)
                }
                Spacer(Modifier.height(48.dp))
            }
        }

        accountChoices?.let { choices ->
            AlertDialog(
                onDismissRequest = onAccountCancelled,
                title = { Text("Call with") },
                text = {
                    Column {
                        choices.forEach { (handle, label) ->
                            TextButton(onClick = { onAccountChosen(handle) }) {
                                Text(label)
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = onAccountCancelled) { Text("Cancel") }
                },
            )
        }
    }

    private fun statusText(call: Call?, state: Int, ended: Boolean): String {
        if (ended || call == null) return "Call ended"
        return when (state) {
            Call.STATE_RINGING -> "Incoming call"
            Call.STATE_DIALING, Call.STATE_CONNECTING, Call.STATE_NEW -> "Calling…"
            Call.STATE_HOLDING -> "On hold"
            Call.STATE_DISCONNECTING, Call.STATE_DISCONNECTED -> "Call ended"
            Call.STATE_SELECT_PHONE_ACCOUNT -> "Choose SIM"
            Call.STATE_ACTIVE -> CallManager.number(call)
            else -> ""
        }
    }

    @Composable
    private fun CallTimer(connectTimeMillis: Long) {
        var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
        LaunchedEffect(Unit) {
            while (true) {
                now = System.currentTimeMillis()
                delay(1_000)
            }
        }
        val elapsed = if (connectTimeMillis > 0) (now - connectTimeMillis) / 1000 else 0
        Text(
            "%d:%02d".format(elapsed / 60, elapsed % 60),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }

    /**
     * Drag the pill: right past the threshold answers, left declines.
     * Springs back if released early. End icons are tap targets as fallback.
     */
    @Composable
    private fun SlideToAnswer(onAnswer: () -> Unit, onDecline: () -> Unit) {
        // Gesture handlers below are installed once; always invoke the latest
        // callbacks so they target the current call, not the first one seen.
        val currentOnAnswer by rememberUpdatedState(onAnswer)
        val currentOnDecline by rememberUpdatedState(onDecline)
        val density = LocalDensity.current
        val trackWidthPx = with(density) { 300.dp.toPx() }
        val thresholdPx = trackWidthPx * 0.32f
        var dragX by remember { mutableFloatStateOf(0f) }
        var dragging by remember { mutableStateOf(false) }
        val animatedX by animateFloatAsState(
            targetValue = if (dragging) dragX else 0f,
            label = "slideAnswer",
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "Slide to answer",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF9AA7B8),
                modifier = Modifier.alpha(
                    1f - (abs(animatedX) / thresholdPx).coerceIn(0f, 1f)
                ),
            )
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(76.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF1C222C)),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 26.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Filled.CallEnd,
                        contentDescription = "Decline",
                        tint = Color(0xFFFF6B5E),
                        modifier = Modifier
                            .size(28.dp)
                            .pointerInput(Unit) {
                                detectTapGestures(onTap = { currentOnDecline() })
                            },
                    )
                    Icon(
                        Icons.Filled.Call,
                        contentDescription = "Answer",
                        tint = Color(0xFF7FB069),
                        modifier = Modifier
                            .size(28.dp)
                            .pointerInput(Unit) {
                                detectTapGestures(onTap = { currentOnAnswer() })
                            },
                    )
                }
                Box(
                    Modifier
                        .offset { IntOffset(animatedX.roundToInt(), 0) }
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                animatedX > thresholdPx * 0.5f -> AnswerGreen
                                animatedX < -thresholdPx * 0.5f -> DeclineRed
                                else -> MaterialTheme.colorScheme.primary
                            }
                        )
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures(
                                onDragStart = { dragging = true },
                                onDragEnd = {
                                    dragging = false
                                    when {
                                        dragX > thresholdPx -> currentOnAnswer()
                                        dragX < -thresholdPx -> currentOnDecline()
                                    }
                                    dragX = 0f
                                },
                                onDragCancel = {
                                    dragging = false
                                    dragX = 0f
                                },
                            ) { change, amount ->
                                change.consume()
                                dragX = (dragX + amount)
                                    .coerceIn(-trackWidthPx / 2, trackWidthPx / 2)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Call,
                        contentDescription = "Slide to answer",
                        tint = Color(0xFF14181F),
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
        }
    }

    @Composable
    private fun InCallControls(call: Call, state: Int) {
        // Subscribe to the change tick so mute/speaker reflect live audio state.
        @Suppress("UNUSED_VARIABLE") val changeTick = tick
        val audio = CallManager.service?.callAudioState
        var showKeypad by remember { mutableStateOf(false) }
        // Recompose on audio changes via the activity tick; read live values.
        val muted = audio?.isMuted == true
        val speaker = audio?.route == CallAudioState.ROUTE_SPEAKER
        val holding = state == Call.STATE_HOLDING

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (showKeypad) {
                DtmfKeypad(call)
                Spacer(Modifier.height(20.dp))
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                CallToggle(Icons.Filled.MicOff, "Mute", muted) {
                    CallManager.service?.let { s ->
                        s.callAudioState?.let { s.setMuted(!it.isMuted) }
                    }
                }
                CallToggle(Icons.Filled.Dialpad, "Keypad", showKeypad) {
                    showKeypad = !showKeypad
                }
                CallToggle(Icons.AutoMirrored.Filled.VolumeUp, "Speaker", speaker) {
                    CallManager.service?.let { s ->
                        val onSpeaker =
                            s.callAudioState?.route == CallAudioState.ROUTE_SPEAKER
                        s.setAudioRoute(
                            if (onSpeaker) CallAudioState.ROUTE_WIRED_OR_EARPIECE
                            else CallAudioState.ROUTE_SPEAKER
                        )
                    }
                }
                CallToggle(
                    Icons.Filled.Pause,
                    if (holding) "Resume" else "Hold",
                    holding,
                ) {
                    if (holding) call.unhold() else call.hold()
                }
            }
            Spacer(Modifier.height(28.dp))
            FilledIconButton(
                onClick = { call.disconnect() },
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = DeclineRed,
                    contentColor = Color.White,
                ),
                modifier = Modifier.size(width = 84.dp, height = 64.dp),
                shape = RoundedCornerShape(50),
            ) {
                Icon(
                    Icons.Filled.CallEnd,
                    contentDescription = "End call",
                    modifier = Modifier.size(30.dp),
                )
            }
        }
    }

    @Composable
    private fun CallToggle(
        icon: ImageVector,
        label: String,
        active: Boolean,
        onClick: () -> Unit,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            FilledIconButton(
                onClick = onClick,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (active) MaterialTheme.colorScheme.primary
                    else Color(0xFF1C222C),
                    contentColor = if (active) Color(0xFF14181F) else Color(0xFFE7EBF1),
                ),
                modifier = Modifier.size(62.dp),
                shape = CircleShape,
            ) {
                Icon(icon, contentDescription = label, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.height(6.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFF9AA7B8),
            )
        }
    }

    /** DTMF pad with press-and-hold tones, like the old keypad. */
    @Composable
    private fun DtmfKeypad(call: Call) {
        val rows = listOf("123", "456", "789", "*0#")
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    row.forEach { digit ->
                        Box(
                            Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1C222C))
                                .pointerInput(digit) {
                                    detectTapGestures(
                                        onPress = {
                                            call.playDtmfTone(digit)
                                            tryAwaitRelease()
                                            call.stopDtmfTone()
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(digit.toString(), fontSize = 24.sp, color = Color(0xFFE7EBF1))
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    companion object {
        const val ACTION_ANSWER = "com.arshaq.buzzmein.ANSWER"
    }
}
