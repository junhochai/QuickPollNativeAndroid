package com.local.quickpollnative

import android.content.ContentValues
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Environment
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : AppCompatActivity() {
    private lateinit var rootLayout: View
    private lateinit var adminScreen: ScrollView
    private lateinit var participantScreen: LinearLayout
    private lateinit var resultsScreen: LinearLayout
    private lateinit var hiddenAdminHotspot: View
    private lateinit var topStatus: TextView
    private lateinit var savePollButton: Button
    private lateinit var addOptionButton: Button
    private lateinit var backToPollButton: Button
    private lateinit var exportCsvButton: Button
    private lateinit var shareCsvButton: Button
    private lateinit var offWhiteThemeButton: Button
    private lateinit var darkBlueThemeButton: Button
    private lateinit var titleInput: EditText
    private lateinit var promptInput: EditText
    private lateinit var optionEditorContainer: LinearLayout
    private lateinit var voteOptionsContainer: LinearLayout
    private lateinit var resultsContainer: LinearLayout
    private lateinit var totalVotesText: TextView
    private lateinit var participantTitle: TextView
    private lateinit var participantPrompt: TextView
    private lateinit var resultsTitle: TextView
    private lateinit var resultsPrompt: TextView
    private lateinit var countdownText: TextView

    private val prefs by lazy { getSharedPreferences("quick_poll_native_local", MODE_PRIVATE) }
    private val handler = Handler(Looper.getMainLooper())
    private val returnToVoteRunnable = Runnable { showParticipantScreen() }
    private var resultsCountdownValue = RESULTS_COUNTDOWN_START
    private val resultsCountdownRunnable = object : Runnable {
        override fun run() {
            countdownText.text = getString(R.string.results_countdown_format, resultsCountdownValue)
            if (resultsCountdownValue <= 0) {
                showParticipantScreen()
            } else {
                resultsCountdownValue -= 1
                handler.postDelayed(this, 1000L)
            }
        }
    }
    private var pendingImageRow: View? = null
    private val imagePickerLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val targetRow = pendingImageRow
        pendingImageRow = null

        if (uri == null || targetRow == null) {
            return@registerForActivityResult
        }

        try {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
        }

        setOptionEditorImage(targetRow, uri.toString())
    }

    private var pollState = PollState.default()
    private var lastSelectedOptionId: String? = null
    private var displayTheme = DisplayTheme.DARK_BLUE
    private var gestureDownX = 0f
    private var gestureDownY = 0f
    private var gestureDownAtMs = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_main)

        bindViews()
        setupButtons()
        setupBackHandler()
        pollState = loadPollState()
        flushSavedPollToCurrentDefaultIfNeeded()
        displayTheme = loadDisplayTheme()
        renderAll()
        showParticipantScreen()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            enterImmersiveMode()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(returnToVoteRunnable)
        handler.removeCallbacks(resultsCountdownRunnable)
    }

    private fun bindViews() {
        rootLayout = findViewById(R.id.rootLayout)
        adminScreen = findViewById(R.id.adminScreen)
        participantScreen = findViewById(R.id.participantScreen)
        resultsScreen = findViewById(R.id.resultsScreen)
        hiddenAdminHotspot = findViewById(R.id.hiddenAdminHotspot)
        topStatus = findViewById(R.id.topStatus)
        savePollButton = findViewById(R.id.savePollButton)
        addOptionButton = findViewById(R.id.addOptionButton)
        backToPollButton = findViewById(R.id.backToPollButton)
        exportCsvButton = findViewById(R.id.exportCsvButton)
        shareCsvButton = findViewById(R.id.shareCsvButton)
        offWhiteThemeButton = findViewById(R.id.offWhiteThemeButton)
        darkBlueThemeButton = findViewById(R.id.darkBlueThemeButton)
        titleInput = findViewById(R.id.titleInput)
        promptInput = findViewById(R.id.promptInput)
        optionEditorContainer = findViewById(R.id.optionEditorContainer)
        voteOptionsContainer = findViewById(R.id.voteOptionsContainer)
        resultsContainer = findViewById(R.id.resultsContainer)
        totalVotesText = findViewById(R.id.totalVotesText)
        participantTitle = findViewById(R.id.participantTitle)
        participantPrompt = findViewById(R.id.participantPrompt)
        resultsTitle = findViewById(R.id.resultsTitle)
        resultsPrompt = findViewById(R.id.resultsPrompt)
        countdownText = findViewById(R.id.countdownText)
    }

    private fun setupButtons() {
        addOptionButton.setOnClickListener {
            if (optionEditorContainer.childCount >= MAX_OPTIONS) {
                setStatus(getString(R.string.max_options_message))
            } else {
                optionEditorContainer.addView(createOptionEditorRow(""))
            }
        }
        offWhiteThemeButton.setOnClickListener { updateDisplayTheme(DisplayTheme.OFF_WHITE) }
        darkBlueThemeButton.setOnClickListener { updateDisplayTheme(DisplayTheme.DARK_BLUE) }
        savePollButton.setOnClickListener { confirmSavePollFromEditor() }
        backToPollButton.setOnClickListener { showParticipantScreen() }
        exportCsvButton.setOnClickListener { exportPollCsv(shareAfterExport = false) }
        shareCsvButton.setOnClickListener { exportPollCsv(shareAfterExport = true) }
        hiddenAdminHotspot.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    gestureDownX = event.x
                    gestureDownY = event.y
                    gestureDownAtMs = event.eventTime
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val dx = gestureDownX - event.x
                    val dy = kotlin.math.abs(event.y - gestureDownY)
                    val edgeStartThreshold = hiddenAdminHotspot.width - ADMIN_EDGE_START_PX
                    val startedFromRightEdge = gestureDownX >= edgeStartThreshold
                    val swipedOpen =
                        startedFromRightEdge &&
                            dx >= ADMIN_SWIPE_THRESHOLD_PX &&
                            dy <= ADMIN_VERTICAL_TOLERANCE_PX
                    if (swipedOpen) {
                        showAdminScreen()
                        true
                    } else {
                        false
                    }
                }
                else -> true
            }
        }
    }

    private fun setupBackHandler() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    resultsScreen.visibility == View.VISIBLE -> showParticipantScreen()
                    adminScreen.visibility == View.VISIBLE -> showParticipantScreen()
                }
            }
        })
    }

    private fun renderAll() {
        applyDisplayTheme()
        renderAdminEditor()
        renderParticipantPoll()
        renderSummary()
    }

    private fun renderAdminEditor() {
        titleInput.setText(pollState.title)
        promptInput.setText(pollState.prompt)
        optionEditorContainer.removeAllViews()
        pollState.options.forEach { option ->
            optionEditorContainer.addView(createOptionEditorRow(option.label, option.imageUri))
        }
    }

    private fun renderParticipantPoll() {
        participantTitle.text = pollState.title
        participantPrompt.text = pollState.prompt
        voteOptionsContainer.removeAllViews()
        val isTwoOptionLayout = pollState.options.size == 2
        voteOptionsContainer.orientation = if (isTwoOptionLayout) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        voteOptionsContainer.weightSum = if (isTwoOptionLayout) 2f else 0f

        val screenWidth = resources.displayMetrics.widthPixels
        val screenHeight = resources.displayMetrics.heightPixels
        val horizontalPadding = resources.getDimensionPixelSize(R.dimen.participant_horizontal_padding) * 2
        val gap = resources.getDimensionPixelSize(R.dimen.vote_card_gap)
        val widthLimitedSquare = ((screenWidth - horizontalPadding - gap) / 2)
        val heightLimitedSquare = (screenHeight * 0.46f).toInt()
        val squareSize = minOf(widthLimitedSquare, heightLimitedSquare).coerceAtLeast(
            resources.getDimensionPixelSize(R.dimen.vote_button_min_height)
        )

        pollState.options.forEachIndexed { index, option ->
            val card = layoutInflater.inflate(R.layout.item_vote_option, voteOptionsContainer, false)
            val image = card.findViewById<ImageView>(R.id.voteOptionImage)
            val labelScrim = card.findViewById<LinearLayout>(R.id.voteOptionLabelScrim)
            val label = card.findViewById<TextView>(R.id.voteOptionLabel)
            val centerLabel = card.findViewById<TextView>(R.id.voteOptionCenterLabel)
            card.background = ContextCompat.getDrawable(this, displayTheme.voteCardDrawableRes)
            labelScrim.background = ContextCompat.getDrawable(this, displayTheme.voteLabelScrimDrawableRes)
            label.setTextColor(displayTheme.voteLabelColor)
            centerLabel.setTextColor(displayTheme.primaryTextColor)

            when {
                option.imageUri.isNullOrBlank() && option.label.isNotBlank() -> {
                    image.visibility = View.GONE
                    label.text = ""
                    labelScrim.visibility = View.GONE
                    centerLabel.text = option.label
                    centerLabel.visibility = View.VISIBLE
                }
                option.label.isBlank() -> {
                    image.visibility = View.VISIBLE
                    centerLabel.text = ""
                    centerLabel.visibility = View.GONE
                    label.text = ""
                    labelScrim.visibility = View.GONE
                    bindImage(image, option.imageUri)
                }
                else -> {
                    image.visibility = View.VISIBLE
                    centerLabel.text = ""
                    centerLabel.visibility = View.GONE
                    label.text = option.label
                    labelScrim.visibility = View.VISIBLE
                    bindImage(image, option.imageUri)
                }
            }
            card.setOnClickListener { recordVote(option.id) }

            val params = if (isTwoOptionLayout) {
                LinearLayout.LayoutParams(squareSize, squareSize).apply {
                    if (index == 0) {
                        marginEnd = gap / 2
                    } else {
                        marginStart = gap / 2
                    }
                }
            } else {
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    resources.getDimensionPixelSize(R.dimen.vote_button_min_height)
                ).apply {
                    topMargin = if (index == 0) 0 else gap
                }
            }
            voteOptionsContainer.addView(card, params)
        }
    }

    private fun renderResults() {
        resultsContainer.removeAllViews()
        resultsTitle.text = getString(R.string.results_heading)
        resultsPrompt.text = pollState.prompt
        countdownText.text = getString(R.string.results_countdown_format, RESULTS_COUNTDOWN_START)

        val totalVotes = pollState.options.sumOf { it.votes }
        pollState.options.forEach { option ->
            val percentage = if (totalVotes == 0) 0.0 else (option.votes.toDouble() / totalVotes.toDouble()) * 100.0
            val card = layoutInflater.inflate(R.layout.item_result_card, resultsContainer, false) as LinearLayout
            val image = card.findViewById<ImageView>(R.id.resultOptionImage)
            val label = card.findViewById<TextView>(R.id.resultOptionLabel)
            val votes = card.findViewById<TextView>(R.id.resultVotes)
            val percent = card.findViewById<TextView>(R.id.resultPercent)
            val track = card.findViewById<View>(R.id.resultBarTrack)
            val barFill = card.findViewById<View>(R.id.resultBarFill)
            val badge = card.findViewById<TextView>(R.id.selectedBadge)

            if (option.imageUri.isNullOrBlank()) {
                image.visibility = View.GONE
            } else {
                image.visibility = View.VISIBLE
                bindImage(image, option.imageUri)
            }

            if (option.label.isBlank()) {
                label.text = ""
                label.visibility = View.GONE
            } else {
                label.text = option.label
                label.visibility = View.VISIBLE
            }
            label.setTextColor(displayTheme.primaryTextColor)
            votes.text = getString(R.string.vote_count_format, option.votes)
            votes.setTextColor(displayTheme.primaryTextColor)
            percent.text = getString(R.string.vote_percent_format, percentage)
            percent.setTextColor(displayTheme.accentTextColor)
            track.background = ContextCompat.getDrawable(this, displayTheme.resultTrackDrawableRes)
            barFill.background = ContextCompat.getDrawable(this, displayTheme.resultFillDrawableRes)
            badge.setTextColor(displayTheme.badgeTextColor)
            badge.background = ContextCompat.getDrawable(this, displayTheme.badgeDrawableRes)

            val widthPercent = percentage.coerceIn(0.0, 100.0)
            barFill.post {
                val trackWidth = (barFill.parent as View).width
                val newWidth = (trackWidth * (widthPercent / 100.0)).toInt().coerceAtLeast(if (option.votes > 0) 12 else 0)
                barFill.layoutParams = barFill.layoutParams.apply { width = newWidth }
                barFill.requestLayout()
            }

            if (option.id == lastSelectedOptionId) {
                card.background = ContextCompat.getDrawable(this, displayTheme.resultCardSelectedDrawableRes)
                badge.visibility = View.VISIBLE
            } else {
                card.background = ContextCompat.getDrawable(this, displayTheme.resultCardDrawableRes)
                badge.visibility = View.GONE
            }

            resultsContainer.addView(card)
        }
    }

    private fun renderSummary() {
        val totalVotes = pollState.options.sumOf { it.votes }
        totalVotesText.text = getString(R.string.total_votes_format, totalVotes)
    }

    private fun exportPollCsv(shareAfterExport: Boolean) {
        val fileName = buildExportFileName()
        val csv = buildPollCsv()
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "text/csv")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/QuickPoll")
        }

        val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        if (uri == null) {
            setStatus(getString(R.string.export_failed_message))
            return
        }

        val saved = try {
            contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8).use { writer ->
                if (writer == null) {
                    false
                } else {
                    writer.write(csv)
                    writer.flush()
                    true
                }
            }
        } catch (_: Exception) {
            false
        }

        if (!saved) {
            contentResolver.delete(uri, null, null)
            setStatus(getString(R.string.export_failed_message))
            return
        }

        if (shareAfterExport) {
            shareCsv(uri)
            setStatus(getString(R.string.share_ready_message, fileName))
        } else {
            setStatus(getString(R.string.export_saved_message, fileName))
        }
    }

    private fun shareCsv(uri: Uri) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, pollState.title.ifBlank { getString(R.string.app_name) })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(shareIntent, getString(R.string.share_csv)))
    }

    private fun buildExportFileName(): String {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val slug = pollState.title
            .trim()
            .replace(Regex("[^\\p{L}\\p{N}]+"), "_")
            .trim('_')
            .take(24)
            .ifBlank { "quick_poll" }
        return "${slug}_${timestamp}.csv"
    }

    private fun buildPollCsv(): String {
        val totalVotes = pollState.options.sumOf { it.votes }
        val rows = mutableListOf<List<String>>()
        rows += listOf("title", pollState.title)
        rows += listOf("prompt", pollState.prompt)
        rows += listOf("theme", displayTheme.name)
        rows += listOf("total_votes", totalVotes.toString())
        rows.add(emptyList())
        rows += listOf("option_id", "label", "has_image", "votes", "percentage")

        pollState.options.forEach { option ->
            val percentage = if (totalVotes == 0) 0.0 else (option.votes.toDouble() / totalVotes.toDouble()) * 100.0
            rows += listOf(
                option.id,
                option.label,
                if (option.imageUri.isNullOrBlank()) "no" else "yes",
                option.votes.toString(),
                String.format(Locale.US, "%.1f", percentage)
            )
        }

        return rows.joinToString("\n") { row ->
            if (row.isEmpty()) {
                ""
            } else {
                row.joinToString(",") { csvEscape(it) }
            }
        }
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    private fun createOptionEditorRow(label: String, imageUri: String? = null): View {
        val row = layoutInflater.inflate(R.layout.item_option_editor, optionEditorContainer, false)
        val input = row.findViewById<EditText>(R.id.optionInput)
        val imagePreview = row.findViewById<ImageView>(R.id.optionImagePreview)
        val imageInfo = row.findViewById<TextView>(R.id.optionImageInfo)
        val chooseImageButton = row.findViewById<Button>(R.id.chooseImageButton)
        val clearImageButton = row.findViewById<Button>(R.id.clearImageButton)
        val removeButton = row.findViewById<Button>(R.id.removeOptionButton)
        input.setText(label)
        setOptionEditorImage(row, imageUri)
        chooseImageButton.setOnClickListener {
            pendingImageRow = row
            imagePickerLauncher.launch(arrayOf("image/*"))
        }
        clearImageButton.setOnClickListener {
            setOptionEditorImage(row, null)
        }
        removeButton.setOnClickListener {
            if (optionEditorContainer.childCount <= MIN_OPTIONS) {
                setStatus(getString(R.string.min_options_message))
            } else {
                optionEditorContainer.removeView(row)
            }
        }
        bindImage(imagePreview, imageUri)
        imageInfo.text = if (imageUri.isNullOrBlank()) {
            getString(R.string.no_image_selected)
        } else {
            getString(R.string.image_selected)
        }
        return row
    }

    private fun confirmSavePollFromEditor() {
        val title = titleInput.text.toString().trim()
        val prompt = promptInput.text.toString().trim()
        val collectedOptions = mutableListOf<PollOption>()

        for (index in 0 until optionEditorContainer.childCount) {
            val row = optionEditorContainer.getChildAt(index)
            val input = row.findViewById<EditText>(R.id.optionInput)
            val label = input.text.toString().trim()
            val imageUri = row.tag as? String
            if (label.isNotEmpty() || !imageUri.isNullOrBlank()) {
                collectedOptions.add(
                    PollOption(
                        id = "option_${index + 1}",
                        label = label,
                        imageUri = imageUri,
                        votes = 0
                    )
                )
            }
        }

        if (title.isEmpty()) {
            setStatus(getString(R.string.validation_title_required))
            return
        }
        if (prompt.isEmpty()) {
            setStatus(getString(R.string.validation_prompt_required))
            return
        }
        if (collectedOptions.size < MIN_OPTIONS) {
            setStatus(getString(R.string.min_options_message))
            return
        }

        val filledLabels = collectedOptions.mapNotNull { option ->
            option.label.takeIf { it.isNotBlank() }?.lowercase()
        }
        if (filledLabels.toSet().size != filledLabels.size) {
            setStatus(getString(R.string.validation_unique_options))
            return
        }

        AlertDialog.Builder(this)
            .setTitle(R.string.save_poll_confirm_title)
            .setMessage(R.string.save_poll_confirm_message)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save_poll_confirm) { _, _ ->
                applySavedPoll(title, prompt, collectedOptions)
            }
            .show()
    }

    private fun applySavedPoll(
        title: String,
        prompt: String,
        collectedOptions: List<PollOption>
    ) {
        pollState = PollState(
            title = title,
            prompt = prompt,
            options = collectedOptions
        )
        lastSelectedOptionId = null
        persistPollState()
        renderAll()
        showParticipantScreen()
        setStatus(getString(R.string.poll_saved_message))
    }

    private fun recordVote(optionId: String) {
        pollState = pollState.copy(
            options = pollState.options.map { option ->
                if (option.id == optionId) option.copy(votes = option.votes + 1) else option
            }
        )
        lastSelectedOptionId = optionId
        persistPollState()
        renderSummary()
        renderResults()
        showResultsScreen()
    }

    private fun showAdminScreen() {
        handler.removeCallbacks(returnToVoteRunnable)
        handler.removeCallbacks(resultsCountdownRunnable)
        adminScreen.visibility = View.VISIBLE
        participantScreen.visibility = View.GONE
        resultsScreen.visibility = View.GONE
        hiddenAdminHotspot.visibility = View.GONE
    }

    private fun showParticipantScreen() {
        handler.removeCallbacks(returnToVoteRunnable)
        handler.removeCallbacks(resultsCountdownRunnable)
        adminScreen.visibility = View.GONE
        participantScreen.visibility = View.VISIBLE
        resultsScreen.visibility = View.GONE
        hiddenAdminHotspot.visibility = View.VISIBLE
        renderParticipantPoll()
    }

    private fun showResultsScreen() {
        adminScreen.visibility = View.GONE
        participantScreen.visibility = View.GONE
        resultsScreen.visibility = View.VISIBLE
        hiddenAdminHotspot.visibility = View.VISIBLE
        handler.removeCallbacks(returnToVoteRunnable)
        handler.removeCallbacks(resultsCountdownRunnable)
        resultsCountdownValue = RESULTS_COUNTDOWN_START
        handler.post(resultsCountdownRunnable)
    }

    private fun setStatus(message: String) {
        topStatus.text = message
        topStatus.visibility = View.VISIBLE
        topStatus.removeCallbacks(hideStatusRunnable)
        topStatus.postDelayed(hideStatusRunnable, STATUS_TIMEOUT_MS)
    }

    private val hideStatusRunnable = Runnable {
        topStatus.visibility = View.GONE
    }

    private fun persistPollState() {
        prefs.edit().putString(KEY_POLL_STATE, pollState.toJson().toString()).apply()
    }

    private fun flushSavedPollToCurrentDefaultIfNeeded() {
        val savedVersion = prefs.getInt(KEY_DEFAULT_POLL_VERSION, 0)
        if (savedVersion < CURRENT_DEFAULT_POLL_VERSION) {
            pollState = PollState.default()
            prefs.edit()
                .putString(KEY_POLL_STATE, pollState.toJson().toString())
                .putInt(KEY_DEFAULT_POLL_VERSION, CURRENT_DEFAULT_POLL_VERSION)
                .apply()
        }
    }

    private fun persistDisplayTheme() {
        prefs.edit().putString(KEY_DISPLAY_THEME, displayTheme.name).apply()
    }

    private fun loadPollState(): PollState {
        val raw = prefs.getString(KEY_POLL_STATE, null) ?: return PollState.default()
        return try {
            migrateLegacyDefaultPoll(PollState.fromJson(JSONObject(raw)))
        } catch (_: Exception) {
            PollState.default()
        }
    }

    private fun migrateLegacyDefaultPoll(state: PollState): PollState {
        val matchesLegacyStarter =
            state.title == LEGACY_DEFAULT_TITLE &&
                state.prompt == LEGACY_DEFAULT_PROMPT &&
                state.options.map { it.label } == listOf("왼쪽", "오른쪽")

        return if (matchesLegacyStarter) {
            PollState.default()
        } else {
            state
        }
    }

    private fun loadDisplayTheme(): DisplayTheme {
        val raw = prefs.getString(KEY_DISPLAY_THEME, DisplayTheme.DARK_BLUE.name) ?: DisplayTheme.DARK_BLUE.name
        return DisplayTheme.entries.firstOrNull { it.name == raw } ?: DisplayTheme.DARK_BLUE
    }

    private fun updateDisplayTheme(theme: DisplayTheme) {
        displayTheme = theme
        persistDisplayTheme()
        applyDisplayTheme()
        renderParticipantPoll()
        renderResults()
    }

    private fun applyDisplayTheme() {
        rootLayout.setBackgroundColor(Color.parseColor("#0E0E0C"))
        adminScreen.setBackgroundColor(Color.parseColor("#0E0E0C"))
        participantScreen.setBackgroundColor(displayTheme.backgroundColor)
        resultsScreen.setBackgroundColor(displayTheme.backgroundColor)
        participantTitle.setTextColor(displayTheme.primaryTextColor)
        participantPrompt.setTextColor(displayTheme.secondaryTextColor)
        resultsTitle.setTextColor(displayTheme.primaryTextColor)
        resultsPrompt.setTextColor(displayTheme.secondaryTextColor)
        countdownText.setTextColor(displayTheme.accentTextColor)
        offWhiteThemeButton.background = ContextCompat.getDrawable(
            this,
            if (displayTheme == DisplayTheme.OFF_WHITE) R.drawable.bg_theme_button_selected_light else R.drawable.bg_theme_button_light
        )
        darkBlueThemeButton.background = ContextCompat.getDrawable(
            this,
            if (displayTheme == DisplayTheme.DARK_BLUE) R.drawable.bg_theme_button_selected_dark else R.drawable.bg_theme_button_dark
        )
        offWhiteThemeButton.setTextColor(
            if (displayTheme == DisplayTheme.OFF_WHITE) Color.WHITE else Color.parseColor("#AEB6C2")
        )
        darkBlueThemeButton.setTextColor(
            if (displayTheme == DisplayTheme.DARK_BLUE) Color.WHITE else Color.parseColor("#AEB6C2")
        )
        offWhiteThemeButton.alpha = if (displayTheme == DisplayTheme.OFF_WHITE) 1f else 0.8f
        darkBlueThemeButton.alpha = if (displayTheme == DisplayTheme.DARK_BLUE) 1f else 0.8f
    }

    private fun enterImmersiveMode() {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    private fun setOptionEditorImage(row: View, imageUri: String?) {
        row.tag = imageUri
        val imagePreview = row.findViewById<ImageView>(R.id.optionImagePreview)
        val imageInfo = row.findViewById<TextView>(R.id.optionImageInfo)
        val clearImageButton = row.findViewById<Button>(R.id.clearImageButton)
        bindImage(imagePreview, imageUri)
        imageInfo.text = if (imageUri.isNullOrBlank()) {
            getString(R.string.no_image_selected)
        } else {
            getString(R.string.image_selected)
        }
        clearImageButton.visibility = if (imageUri.isNullOrBlank()) View.GONE else View.VISIBLE
    }

    private fun bindImage(imageView: ImageView, imageUri: String?) {
        if (imageUri.isNullOrBlank()) {
            imageView.setImageDrawable(ContextCompat.getDrawable(this, R.drawable.bg_image_placeholder))
            imageView.scaleType = ImageView.ScaleType.CENTER
            imageView.alpha = 0.75f
            return
        }

        try {
            imageView.setImageURI(Uri.parse(imageUri))
            imageView.scaleType = ImageView.ScaleType.FIT_CENTER
            imageView.alpha = 1f
        } catch (_: Exception) {
            imageView.setImageDrawable(ContextCompat.getDrawable(this, R.drawable.bg_image_placeholder))
            imageView.scaleType = ImageView.ScaleType.CENTER
            imageView.alpha = 0.75f
        }
    }

    companion object {
        private const val KEY_POLL_STATE = "poll_state"
        private const val KEY_DISPLAY_THEME = "display_theme"
        private const val KEY_DEFAULT_POLL_VERSION = "default_poll_version"
        private const val CURRENT_DEFAULT_POLL_VERSION = 2
        private const val STATUS_TIMEOUT_MS = 2400L
        private const val RESULTS_COUNTDOWN_START = 4
        private const val MIN_OPTIONS = 2
        private const val MAX_OPTIONS = 12
        private const val ADMIN_SWIPE_THRESHOLD_PX = 72
        private const val ADMIN_VERTICAL_TOLERANCE_PX = 72
        private const val ADMIN_EDGE_START_PX = 28
        private const val LEGACY_DEFAULT_TITLE = "어느 쪽이 더 잘 맞나요?"
        private const val LEGACY_DEFAULT_PROMPT = "해당하는 선택지를 탭하세요."
    }
}

enum class DisplayTheme(
    val backgroundColor: Int,
    val primaryTextColor: Int,
    val secondaryTextColor: Int,
    val accentTextColor: Int,
    val voteLabelColor: Int,
    val badgeTextColor: Int,
    val voteCardDrawableRes: Int,
    val voteLabelScrimDrawableRes: Int,
    val resultCardDrawableRes: Int,
    val resultCardSelectedDrawableRes: Int,
    val resultTrackDrawableRes: Int,
    val resultFillDrawableRes: Int,
    val badgeDrawableRes: Int
) {
    OFF_WHITE(
        backgroundColor = Color.parseColor("#F5F1E6"),
        primaryTextColor = Color.parseColor("#1F2430"),
        secondaryTextColor = Color.parseColor("#5B6475"),
        accentTextColor = Color.parseColor("#2B63D9"),
        voteLabelColor = Color.parseColor("#1F2430"),
        badgeTextColor = Color.WHITE,
        voteCardDrawableRes = R.drawable.bg_vote_option_light,
        voteLabelScrimDrawableRes = R.drawable.bg_vote_label_scrim_light,
        resultCardDrawableRes = R.drawable.bg_result_card_light,
        resultCardSelectedDrawableRes = R.drawable.bg_result_card_selected_light,
        resultTrackDrawableRes = R.drawable.bg_result_track_light,
        resultFillDrawableRes = R.drawable.bg_result_fill_light,
        badgeDrawableRes = R.drawable.bg_selected_badge_light
    ),
    DARK_BLUE(
        backgroundColor = Color.parseColor("#DCEFFA"),
        primaryTextColor = Color.parseColor("#16314F"),
        secondaryTextColor = Color.parseColor("#55708B"),
        accentTextColor = Color.parseColor("#2B63D9"),
        voteLabelColor = Color.WHITE,
        badgeTextColor = Color.WHITE,
        voteCardDrawableRes = R.drawable.bg_vote_option_dark,
        voteLabelScrimDrawableRes = R.drawable.bg_vote_label_scrim_dark,
        resultCardDrawableRes = R.drawable.bg_result_card_dark,
        resultCardSelectedDrawableRes = R.drawable.bg_result_card_selected_dark,
        resultTrackDrawableRes = R.drawable.bg_result_track_dark,
        resultFillDrawableRes = R.drawable.bg_result_fill_dark,
        badgeDrawableRes = R.drawable.bg_selected_badge_dark
    )
}

data class PollState(
    val title: String,
    val prompt: String,
    val options: List<PollOption>
) {
    fun toJson(): JSONObject {
        val json = JSONObject()
        json.put("title", title)
        json.put("prompt", prompt)
        json.put("options", JSONArray().apply {
            options.forEach { put(it.toJson()) }
        })
        return json
    }

    companion object {
        fun default(): PollState = PollState(
            title = "어느 쪽이 '부바'인가요?",
            prompt = "부바라고 생각하는 쪽을 탭하세요.",
            options = listOf(
                PollOption(id = "option_1", label = "왼쪽", votes = 0),
                PollOption(id = "option_2", label = "오른쪽", votes = 0)
            )
        )

        fun fromJson(json: JSONObject): PollState {
            val optionsJson = json.optJSONArray("options") ?: JSONArray()
            val options = buildList {
                for (index in 0 until optionsJson.length()) {
                    add(PollOption.fromJson(optionsJson.getJSONObject(index)))
                }
            }.ifEmpty { default().options }

            return PollState(
                title = json.optString("title", default().title),
                prompt = json.optString("prompt", default().prompt),
                options = options
            )
        }
    }
}

data class PollOption(
    val id: String,
    val label: String,
    val imageUri: String? = null,
    val votes: Int
) {
    fun toJson(): JSONObject {
        val json = JSONObject()
        json.put("id", id)
        json.put("label", label)
        json.put("imageUri", imageUri)
        json.put("votes", votes)
        return json
    }

    companion object {
        fun fromJson(json: JSONObject): PollOption = PollOption(
            id = json.optString("id"),
            label = json.optString("label"),
            imageUri = json.optString("imageUri").takeIf { it.isNotBlank() },
            votes = json.optInt("votes", 0)
        )
    }
}
