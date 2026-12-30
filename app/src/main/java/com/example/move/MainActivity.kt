
package com.example.move

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.HorizontalScrollView
import androidx.appcompat.app.AppCompatActivity
import android.text.InputType
import android.widget.EditText
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.CustomCredential
import androidx.credentials.exceptions.GetCredentialException
import androidx.lifecycle.lifecycleScope
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.google.firebase.Firebase
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.ai


class MainActivity : AppCompatActivity() {

    private data class AiWorkoutExercise(
        val section: String,
        val name: String,
        val instructions: String
    )

    private data class AiWorkoutPlan(
        val title: String,
        val description: String,
        val durationMinutes: Int,
        val intensity: String,
        val explanation: String,
        val exercises: List<AiWorkoutExercise>
    )
    private var isGeneratingWorkout = false

    private var currentAiWorkoutPlan: AiWorkoutPlan? = null

    private val db: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance()
    }
    private val cream = Color.rgb(250, 247, 242)
    private val plum = Color.rgb(83, 62, 91)
    private val lavender = Color.rgb(238, 230, 242)
    private val muted = Color.rgb(126, 116, 128)
    private val sage = Color.rgb(230, 238, 226)
    private val darkText = Color.rgb(53, 45, 56)
    private val white = Color.WHITE

    private var selectedGoal = "Strength"
    private var selectedLevel = "Intermediate"
    private var selectedDuration = "30 minutes"
    private val selectedActivities = mutableSetOf("Strength", "Pilates")

    private var selectedEnergy = "Moderate"

    private var cycleLength = 28
    private var periodDuration = 5

    private var selectedLastPeriodDate = ""
    private var cycleIsIrregular = false

    private val selectedSymptoms = mutableSetOf<String>()

    private var isInitialOnboarding = false
    private var cycleSetupComplete = false



    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        FirebaseApp.initializeApp(this)

        if (BuildConfig.DEBUG) {
            FirebaseAppCheck.getInstance()
                .installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
        }

        window.statusBarColor = cream
        window.navigationBarColor = cream
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or
                    View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        showWelcome()
    }


    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun background(
        color: Int,
        radius: Int = 18,
        strokeColor: Int? = null
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            if (strokeColor != null) {
                setStroke(dp(1), strokeColor)
            }
        }
    }

    private fun text(
        value: String,
        size: Float,
        color: Int = darkText,
        bold: Boolean = false
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER_VERTICAL
            includeFontPadding = true
        }
    }

    private fun vertical(): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

    private fun horizontal(): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

    private fun addSpace(parent: LinearLayout, height: Int) {
        parent.addView(View(this), LinearLayout.LayoutParams(1, dp(height)))
    }

    private fun label(
        parent: LinearLayout,
        value: String,
        size: Float = 16f,
        color: Int = darkText,
        bold: Boolean = false
    ) {
        parent.addView(
            text(value, size, color, bold),
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
    }

    private fun makeButton(
        value: String,
        filled: Boolean = true,
        onClick: () -> Unit
    ): Button {
        return Button(this).apply {
            text = value
            textSize = 14f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(if (filled) white else plum)
            background = background(
                if (filled) plum else cream,
                28,
                if (filled) null else lavender
            )
            minHeight = dp(52)
            setPadding(dp(16), dp(8), dp(16), dp(8))
            setOnClickListener { onClick() }
        }
    }

    private fun addButton(
        parent: LinearLayout,
        value: String,
        filled: Boolean = true,
        onClick: () -> Unit
    ) {
        val button = makeButton(value, filled, onClick)
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(54)
        )
        params.bottomMargin = dp(10)
        parent.addView(button, params)
    }

    private fun chip(
        value: String,
        selected: Boolean,
        onClick: () -> Unit
    ): TextView {
        return text(
            value,
            13f,
            if (selected) plum else muted,
            selected
        ).apply {
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(12), dp(8), dp(12))
            background = background(
                if (selected) lavender else white,
                14,
                if (selected) plum else Color.rgb(232, 225, 233)
            )
            setOnClickListener { onClick() }
        }
    }

    private fun optionRow(
        parent: LinearLayout,
        options: List<String>,
        selected: String,
        onSelect: (String) -> Unit
    ) {
        val row = horizontal()
        options.forEachIndexed { index, option ->
            val view = chip(option, option == selected) {
                onSelect(option)
            }
            val params = LinearLayout.LayoutParams(
                0,
                dp(48),
                1f
            )
            if (index < options.lastIndex) params.marginEnd = dp(7)
            row.addView(view, params)
        }
        parent.addView(row)
    }

    private fun startPage(): LinearLayout {

        val root = vertical()
        root.setBackgroundColor(cream)

        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->

            val systemBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
            )

            view.updatePadding(
                top = systemBars.top,
                bottom = systemBars.bottom
            )

            insets
        }

        return root
    }


    private fun addBottomNavigation(
        root: LinearLayout,
        selectedIndex: Int
    ) {
        val nav = horizontal().apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(8))
            background = background(cream, 0)
        }

        val navItems = listOf(
            "⌂\nHome",
            "♧\nWorkouts",
            "▦\nCycle",
            "◷\nProgress",
            "♙\nProfile"
        )

        navItems.forEachIndexed { index, item ->
            val navItem = text(
                item,
                12f,
                if (index == selectedIndex) plum else muted,
                index == selectedIndex
            ).apply {
                gravity = Gravity.CENTER
                setPadding(dp(4), dp(8), dp(4), dp(8))

                setOnClickListener {
                    when (index) {
                        0 -> showHome()
                        1 -> showWorkout()
                        2 -> showCycle()
                        3 -> showProgress()
                        4 -> showAccountProfile()
                    }
                }
            }

            nav.addView(
                navItem,
                LinearLayout.LayoutParams(
                    0,
                    dp(54),
                    1f
                )
            )
        }

        root.addView(
            nav,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(64)
            )
        )
    }

    private fun showWelcome() {
        val root = startPage()

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setPadding(20, dp(44), 20, dp(20))
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(12), dp(20), dp(12))
        }

        content.addView(
            text("HerMove", 26f, plum, true).apply {
                gravity = Gravity.CENTER
            }
        )

        addSpace(content, 20)

        val hero = vertical().apply {
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(20), dp(18), dp(20))
            background = background(lavender, 28)
        }

        hero.addView(
            TextView(this).apply {
                text = "✦  YOUR BODY. YOUR PACE."
                textSize = 15f
                setTextColor(plum)
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addSpace(hero, 18)

        hero.addView(
            TextView(this).apply {
                text = "🧘🏻‍♀️"
                textSize = 48f
                gravity = Gravity.CENTER
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addSpace(hero, 16)

        hero.addView(
            TextView(this).apply {
                text = "MOVEMENT, MADE PERSONAL"
                textSize = 15f
                setTextColor(plum)
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        content.addView(
            hero,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(190)
            ).apply { bottomMargin = dp(26) }
        )

        content.addView(
            text("Move with your cycle.", 30f, plum).apply {
                gravity = Gravity.CENTER
            }
        )

        addSpace(content, 12)

        content.addView(
            text(
                "Fitness that fits your goals, with cycle tracking to help you understand your rhythms. Make room for how you feel.",
                16f,
                muted
            ).apply {
                gravity = Gravity.CENTER
            }
        )

        addSpace(content, 24)

        addButton(content, "Get Started   →") {
            FirebaseAuth.getInstance().signOut()

            isInitialOnboarding = true
            cycleSetupComplete = false

            selectedGoal = "Strength"
            selectedLevel = "Intermediate"
            selectedDuration = "30 minutes"
            selectedActivities.clear()
            selectedActivities.addAll(listOf("Strength", "Pilates"))

            selectedEnergy = "Moderate"
            cycleLength = 28
            periodDuration = 5
            selectedLastPeriodDate = ""
            cycleIsIrregular = false
            selectedSymptoms.clear()

            showProfile()
        }

        addButton(content, "Log In", false) {
            isInitialOnboarding = false
            showLogin()
        }

        addSpace(content, 18)

        label(
            content,
            "Personal guidance. Always at your own pace.",
            13f,
            muted
        )

        scroll.addView(content)
        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
        )

        setContentView(root)
    }

    private fun signInWithGoogle() {
        val credentialManager = CredentialManager.create(this)

        val googleIdOption = GetGoogleIdOption.Builder()
            .setServerClientId(getString(R.string.default_web_client_id))
            .setFilterByAuthorizedAccounts(false)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        lifecycleScope.launch {
            try {
                val result = credentialManager.getCredential(
                    context = this@MainActivity,
                    request = request
                )

                val credential = result.credential

                if (
                    credential is CustomCredential &&
                    credential.type ==
                    GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    val googleCredential =
                        GoogleIdTokenCredential.createFrom(credential.data)

                    val firebaseCredential = GoogleAuthProvider.getCredential(
                        googleCredential.idToken,
                        null
                    )

                    FirebaseAuth.getInstance()
                        .signInWithCredential(firebaseCredential)
                        .addOnCompleteListener(this@MainActivity) { task ->
                            if (task.isSuccessful) {
                                Toast.makeText(
                                    this@MainActivity,
                                    "Google sign-in successful!",
                                    Toast.LENGTH_SHORT
                                ).show()

                                saveGoogleUserAndOpenDashboard()

                            } else {
                                Toast.makeText(
                                    this@MainActivity,
                                    task.exception?.localizedMessage
                                        ?: "Google sign-in failed",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                } else {
                    Toast.makeText(
                        this@MainActivity,
                        "Please choose a Google account.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } catch (e: GetCredentialException) {
                Toast.makeText(
                    this@MainActivity,
                    e.localizedMessage ?: "Unable to sign in with Google",
                    Toast.LENGTH_LONG
                ).show()
            } catch (e: Exception) {
                Toast.makeText(
                    this@MainActivity,
                    e.localizedMessage ?: "Something went wrong",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun saveGoogleUserAndOpenDashboard() {
        val user = FirebaseAuth.getInstance().currentUser

        if (user == null) {
            showWelcome()
            return
        }

        val userData = hashMapOf<String, Any>(
            "fullName" to (user.displayName ?: "User"),
            "email" to (user.email ?: ""),
            "lastLoginAt" to FieldValue.serverTimestamp()
        )

        db.collection("users")
            .document(user.uid)
            .set(
                userData,
                com.google.firebase.firestore.SetOptions.merge()
            )
            .addOnSuccessListener {

                isInitialOnboarding = false

                Toast.makeText(
                    this,
                    "Google sign-in successful!",
                    Toast.LENGTH_SHORT
                ).show()

                showHome()
            }
            .addOnFailureListener { error ->

                Toast.makeText(
                    this,
                    "Could not save your profile: ${error.localizedMessage}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    private fun loadUserProfileAfterLogin() {
        val user = FirebaseAuth.getInstance().currentUser

        if (user == null) {
            showWelcome()
            return
        }

        db.collection("users")
            .document(user.uid)
            .get()
            .addOnSuccessListener { document ->

                if (!document.exists()) {
                    val profile = hashMapOf<String, Any>(
                        "fullName" to (user.displayName ?: "User"),
                        "email" to (user.email ?: ""),
                        "createdAt" to FieldValue.serverTimestamp()
                    )

                    db.collection("users")
                        .document(user.uid)
                        .set(profile)
                        .addOnSuccessListener {
                            isInitialOnboarding = false
                            showProfile()
                        }

                    return@addOnSuccessListener
                }

                selectedGoal = document.getString("fitnessGoal") ?: "Strength"
                selectedLevel = document.getString("fitnessLevel") ?: "Intermediate"
                selectedDuration = document.getString("workoutDuration") ?: "30 minutes"

                selectedActivities.clear()
                selectedActivities.addAll(
                    (document.get("preferredActivities") as? List<*>)
                        ?.filterIsInstance<String>()
                        ?: listOf("Strength", "Pilates")
                )

                selectedLastPeriodDate = document.getString("lastPeriodDate") ?: ""
                cycleIsIrregular = document.getBoolean("cycleIsIrregular") ?: false
                cycleLength = (document.getLong("cycleLength") ?: 28L).toInt()
                periodDuration = (document.getLong("periodDuration") ?: 5L).toInt()
                selectedEnergy = document.getString("periodEnergy") ?: "Moderate"

                selectedSymptoms.clear()
                selectedSymptoms.addAll(
                    (document.get("periodSymptoms") as? List<*>)
                        ?.filterIsInstance<String>()
                        ?: emptyList()
                )

                val fitnessComplete =
                    document.getBoolean("fitnessSetupComplete")
                        ?: document.contains("fitnessGoal")

                val cycleComplete =
                    document.getBoolean("cycleSetupComplete")
                        ?: (selectedLastPeriodDate.isNotEmpty() || cycleIsIrregular)

                isInitialOnboarding = false

                when {
                    !fitnessComplete -> showProfile()
                    !cycleComplete -> showCycleSetup()
                    else -> showHome()
                }
            }
            .addOnFailureListener {
                Toast.makeText(
                    this,
                    "Could not load your account details: ${it.localizedMessage}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    private fun showProfile() {

        val page = startPage()

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setBackgroundColor(cream)
        }

        val root = vertical().apply {
            setPadding(dp(22), dp(24), dp(22), dp(28))
        }

        // Header
        val back = text("‹   YOUR FITNESS PROFILE", 13f, muted, true)
        back.setOnClickListener { showWelcome() }
        root.addView(back)

        addSpace(root, 24)

        label(root, "STEP 1 OF 2", 11f, plum, true)
        addSpace(root, 8)

        val progress = View(this).apply {
            background = background(plum, 5)
        }

        root.addView(
            progress,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(4)
            )
        )

        addSpace(root, 24)

        label(root, "Let's find your rhythm.", 30f, plum)
        addSpace(root, 8)

        label(
            root,
            "A few details to shape your recommendations. You can change these anytime.",
            14f,
            muted
        )

        addSpace(root, 26)

        // FITNESS GOAL
        label(root, "What's your main goal?", 17f, darkText, true)
        addSpace(root, 5)
        label(root, "Choose one focus.", 13f, muted)
        addSpace(root, 12)

        optionRow(
            root,
            listOf("Strength", "Endurance", "General fitness"),
            selectedGoal
        ) {
            selectedGoal = it
            showProfile()
        }

        addSpace(root, 24)

        // EXPERIENCE LEVEL
        label(root, "Your experience level", 17f, darkText, true)
        addSpace(root, 5)
        label(root, "Choose the level that feels right.", 13f, muted)
        addSpace(root, 12)

        optionRow(
            root,
            listOf("Beginner", "Intermediate", "Advanced"),
            selectedLevel
        ) {
            selectedLevel = it
            showProfile()
        }

        addSpace(root, 24)

        // WORKOUT DURATION
        label(root, "Time for your workout", 17f, darkText, true)
        addSpace(root, 5)
        label(root, "Your usual session length.", 13f, muted)
        addSpace(root, 12)

        optionRow(
            root,
            listOf("15 minutes", "30 minutes", "45 minutes"),
            selectedDuration
        ) {
            selectedDuration = it
            showProfile()
        }

        addSpace(root, 26)

        // ACTIVITY PREFERENCES
        label(root, "How do you like to move?", 17f, darkText, true)
        addSpace(root, 5)
        label(root, "Select all that you enjoy.", 13f, muted)
        addSpace(root, 14)

        val activityRows = listOf(
            listOf("Strength", "Pilates"),
            listOf("HIIT", "Yoga"),
            listOf("Cardio", "Stretching")
        )

        activityRows.forEach { activities ->

            val row = horizontal()

            activities.forEachIndexed { index, activity ->

                val activityChip = chip(
                    activity,
                    selectedActivities.contains(activity)
                ) {
                    if (selectedActivities.contains(activity)) {
                        selectedActivities.remove(activity)
                    } else {
                        selectedActivities.add(activity)
                    }

                    showProfile()
                }

                val params = LinearLayout.LayoutParams(
                    0,
                    dp(48),
                    1f
                )

                if (index == 0) {
                    params.marginEnd = dp(8)
                }

                row.addView(activityChip, params)
            }

            root.addView(row)
            addSpace(root, 8)
        }

        addSpace(root, 16)

        // PROFILE SUMMARY
        val summary = vertical().apply {
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = background(sage, 14)
        }

        label(
            summary,
            "Your fitness profile",
            14f,
            Color.rgb(81, 106, 77),
            true
        )

        addSpace(summary, 8)

        label(
            summary,
            "$selectedGoal • $selectedLevel • $selectedDuration",
            13f,
            darkText
        )

        addSpace(summary, 5)

        label(
            summary,
            "Activities: ${
                selectedActivities.joinToString(", ")
            }",
            13f,
            muted
        )

        root.addView(
            summary,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addSpace(root, 24)

        // CONTINUE BUTTON
        addButton(root, "Continue   →") {

            if (selectedActivities.isEmpty()) {

                Toast.makeText(
                    this,
                    "Please select at least one activity.",
                    Toast.LENGTH_SHORT
                ).show()

            } else {

                showCycleSetup()
            }
        }

        addSpace(root, 12)

        val planText = text(
            "Your plan can adapt as you do.",
            12f,
            muted
        ).apply {
            gravity = android.view.Gravity.CENTER
        }

        root.addView(
            planText,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addSpace(root, 12)

        scroll.addView(
            root,
            android.widget.FrameLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        page.addView(
            scroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        setContentView(page)
    }


    private fun showCycleSetup() {

        val page = startPage()

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setBackgroundColor(cream)
        }

        val root = vertical().apply {
            setPadding(dp(22), dp(48), dp(22), dp(24))
        }

        // Back
        val back = text("‹   BACK TO FITNESS PROFILE", 13f, muted, true)
        back.setOnClickListener {
            showProfile()
        }
        root.addView(back)

        addSpace(root, 22)

        // Step indicator
        label(root, "STEP 2 OF 2", 11f, plum, true)
        addSpace(root, 8)

        val progress = View(this).apply {
            background = background(plum, 5)
        }

        root.addView(
            progress,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(4)
            )
        )

        addSpace(root, 22)

        // Heading
        label(root, "Your cycle, your way.", 29f, plum)
        addSpace(root, 8)

        label(
            root,
            "A few details help us personalise your movement recommendations.",
            14f,
            muted
        )

        addSpace(root, 24)

        // Last period date
        label(root, "When did your last period start?", 16f, darkText, true)
        addSpace(root, 10)

        val periodDate = text(
            if (selectedLastPeriodDate.isEmpty())
                "Select your date"
            else
                selectedLastPeriodDate,
            15f,
            if (selectedLastPeriodDate.isEmpty()) muted else plum
        ).apply {

            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = background(white, 14, lavender)

            setOnClickListener {

                val calendar = java.util.Calendar.getInstance()

                android.app.DatePickerDialog(
                    this@MainActivity,
                    { _, year, month, day ->

                        selectedLastPeriodDate = String.format(
                            java.util.Locale.getDefault(),
                            "%02d / %02d / %04d",
                            day,
                            month + 1,
                            year
                        )

                        text = selectedLastPeriodDate
                        setTextColor(plum)

                    },
                    calendar.get(java.util.Calendar.YEAR),
                    calendar.get(java.util.Calendar.MONTH),
                    calendar.get(java.util.Calendar.DAY_OF_MONTH)
                ).apply {

                    datePicker.maxDate = System.currentTimeMillis()

                }.show()
            }
        }

        root.addView(
            periodDate,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(54)
            )
        )

        // Irregular cycle option
        addSpace(root, 8)

        val irregularCheckBox = android.widget.CheckBox(this).apply {
            text = "My cycle is irregular / I'm not sure"
            textSize = 14f
            setTextColor(darkText)
            buttonTintList =
                android.content.res.ColorStateList.valueOf(plum)

            isChecked = cycleIsIrregular

            setOnCheckedChangeListener { _, checked ->
                cycleIsIrregular = checked
            }
        }

        root.addView(irregularCheckBox)

        addSpace(root, 24)

        // Cycle length
        label(root, "Average cycle length", 16f, darkText, true)
        addSpace(root, 6)

        label(root, "Days between the start of two periods.", 13f, muted)
        addSpace(root, 12)

        val cycleRow = horizontal()

        val cycleMinus = makeButton("−", false) {
            if (cycleLength > 21) {
                cycleLength--
                showCycleSetup()
            }
        }

        val cycleValue = text(
            "$cycleLength days",
            18f,
            plum,
            true
        ).apply {
            gravity = Gravity.CENTER
        }

        val cyclePlus = makeButton("+", false) {
            if (cycleLength < 45) {
                cycleLength++
                showCycleSetup()
            }
        }

        cycleRow.addView(
            cycleMinus,
            LinearLayout.LayoutParams(dp(65), dp(48))
        )

        cycleRow.addView(
            cycleValue,
            LinearLayout.LayoutParams(0, dp(48), 1f)
        )

        cycleRow.addView(
            cyclePlus,
            LinearLayout.LayoutParams(dp(65), dp(48))
        )

        root.addView(cycleRow)

        label(root, "Choose between 21 and 45 days.", 12f, muted)

        addSpace(root, 24)

        // Period duration
        label(root, "Period duration", 16f, darkText, true)
        addSpace(root, 6)

        label(root, "How many days does your period last?", 13f, muted)
        addSpace(root, 12)

        val durationRow = horizontal()

        val durationMinus = makeButton("−", false) {
            if (periodDuration > 2) {
                periodDuration--
                showCycleSetup()
            }
        }

        val durationValue = text(
            "$periodDuration days",
            18f,
            plum,
            true
        ).apply {
            gravity = Gravity.CENTER
        }

        val durationPlus = makeButton("+", false) {
            if (periodDuration < 10) {
                periodDuration++
                showCycleSetup()
            }
        }

        durationRow.addView(
            durationMinus,
            LinearLayout.LayoutParams(dp(65), dp(48))
        )

        durationRow.addView(
            durationValue,
            LinearLayout.LayoutParams(0, dp(48), 1f)
        )

        durationRow.addView(
            durationPlus,
            LinearLayout.LayoutParams(dp(65), dp(48))
        )

        root.addView(durationRow)

        label(root, "Choose between 2 and 10 days.", 12f, muted)

        addSpace(root, 24)

        // Energy
        label(root, "Your energy during periods", 16f, darkText, true)
        addSpace(root, 6)

        label(root, "How do you usually feel?", 13f, muted)
        addSpace(root, 12)

        val energyOptions = listOf(
            "Low",
            "Moderate",
            "High",
            "Varies"
        )

        energyOptions.chunked(2).forEach { rowOptions ->

            val row = horizontal()

            rowOptions.forEachIndexed { index, energy ->

                val energyChip = chip(
                    energy,
                    energy == selectedEnergy
                ) {
                    selectedEnergy = energy
                    showCycleSetup()
                }

                val params = LinearLayout.LayoutParams(
                    0,
                    dp(48),
                    1f
                )

                if (index == 0) {
                    params.marginEnd = dp(8)
                }

                row.addView(energyChip, params)
            }

            if (rowOptions.size == 1) {
                row.addView(
                    View(this),
                    LinearLayout.LayoutParams(0, dp(48), 1f)
                )
            }

            root.addView(row)
            addSpace(root, 8)
        }

        addSpace(root, 16)

        // Symptoms
        label(root, "Symptoms during periods", 16f, darkText, true)
        addSpace(root, 6)

        label(root, "Select all that you experience.", 13f, muted)
        addSpace(root, 12)

        val symptoms = listOf(
            // Pain and discomfort
            "Menstrual cramps",
            "Lower back pain",
            "Body aches",
            "Pelvic pain",
            "Headache",
            "Breast tenderness",

            // Energy and physical symptoms
            "Fatigue",
            "Low energy",
            "Bloating",
            "Nausea",
            "Dizziness",
            "Diarrhoea",
            "Constipation",

            // Emotional symptoms
            "Mood swings",
            "Irritability",
            "Anxiety",
            "Feeling emotional",

            // Other
            "Food cravings",
            "Difficulty sleeping",
            "Other"
        )

        symptoms.forEach { symptom ->

            val checkbox = android.widget.CheckBox(this).apply {

                text = symptom
                textSize = 14f
                setTextColor(darkText)

                buttonTintList =
                    android.content.res.ColorStateList.valueOf(plum)

                isChecked = selectedSymptoms.contains(symptom)

                setOnCheckedChangeListener { _, checked ->

                    if (checked) {
                        selectedSymptoms.add(symptom)
                    } else {
                        selectedSymptoms.remove(symptom)
                    }
                }
            }

            root.addView(checkbox)
        }

        addSpace(root, 24)

        // Information card
        val note = vertical().apply {
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = background(sage, 16)
        }

        label(note, "Your cycle is personal.", 15f, plum, true)
        addSpace(note, 6)

        label(
            note,
            "Cycle estimates can vary. HerMove provides fitness guidance, not medical advice.",
            13f,
            muted
        )

        root.addView(note)

        addSpace(root, 24)

        // Complete setup
        addButton(root, "Complete Setup   →") {

            if (selectedLastPeriodDate.isEmpty() && !cycleIsIrregular) {

                Toast.makeText(
                    this,
                    "Please select your last period date or mark your cycle as irregular.",
                    Toast.LENGTH_SHORT
                ).show()

            } else {

                cycleSetupComplete = true

                if (isInitialOnboarding) {
                    showCreateAccount()
                } else {
                    saveCycleSetupAndContinue()
                }
            }
        }

// Skip for now
        addButton(root, "Skip for now", false) {

            cycleSetupComplete = false

            if (isInitialOnboarding) {
                showCreateAccount()
            } else {
                Toast.makeText(
                    this,
                    "You can complete your cycle information later.",
                    Toast.LENGTH_SHORT
                ).show()

                showAccountProfile()
            }
        }

        addSpace(root, 10)

        // Back to profile
        addButton(root, "Back to Profile", false) {
            showProfile()
        }

        addSpace(root, 12)

        label(
            root,
            "You can update your cycle information anytime.",
            12f,
            muted
        )

        // ScrollView contains the complete screen
        scroll.addView(
            root,
            android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )

        page.addView(
            scroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        setContentView(page)
    }

    private fun saveCycleSetupAndContinue() {
        val user = FirebaseAuth.getInstance().currentUser

        if (user == null) {
            showWelcome()
            return
        }

        val cycleData = hashMapOf<String, Any>(
            "lastPeriodDate" to selectedLastPeriodDate,
            "cycleIsIrregular" to cycleIsIrregular,
            "cycleLength" to cycleLength,
            "periodDuration" to periodDuration,
            "periodEnergy" to selectedEnergy,
            "periodSymptoms" to selectedSymptoms.toList(),
            "cycleSetupComplete" to true
        )

        db.collection("users")
            .document(user.uid)
            .update(cycleData)
            .addOnSuccessListener {
                isInitialOnboarding = false

                Toast.makeText(
                    this,
                    "Cycle information saved!",
                    Toast.LENGTH_SHORT
                ).show()

                showAccountProfile()
            }
            .addOnFailureListener {
                Toast.makeText(
                    this,
                    "Could not save cycle information: ${it.localizedMessage}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }





    private fun showCycle() {
        val root = startPage()

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setBackgroundColor(cream)
        }

        val content = vertical().apply {
            setPadding(dp(20), dp(44), dp(20), dp(24))
        }

        fun normalisedCalendar(calendar: java.util.Calendar): java.util.Calendar {
            return (calendar.clone() as java.util.Calendar).apply {
                set(java.util.Calendar.HOUR_OF_DAY, 0)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }
        }

        val today = normalisedCalendar(java.util.Calendar.getInstance())

        val dateFormatter = java.text.SimpleDateFormat(
            "yyyy-MM-dd",
            java.util.Locale.getDefault()
        )

        val displayFormatter = java.text.SimpleDateFormat(
            "d MMM yyyy",
            java.util.Locale.getDefault()
        )

        val inputFormatter = java.text.SimpleDateFormat(
            "dd / MM / yyyy",
            java.util.Locale.getDefault()
        ).apply {
            isLenient = false
        }

        val lastPeriodCalendar = try {
            inputFormatter.parse(selectedLastPeriodDate)?.let {
                normalisedCalendar(
                    java.util.Calendar.getInstance().apply { time = it }
                )
            }
        } catch (e: Exception) {
            null
        }

        val daysPassed = lastPeriodCalendar?.let {
            ((today.timeInMillis - it.timeInMillis) / 86400000L).toInt()
        }

        val user = FirebaseAuth.getInstance().currentUser
        val userDocument = user?.let {
            db.collection("users").document(it.uid)
        }

        val periodDatesCollection = userDocument?.collection("periodDays")
        val symptomsCollection = userDocument?.collection("dailySymptoms")

        val actualPeriodDates = mutableSetOf<String>()
        val selectedTodaySymptoms = mutableSetOf<String>()

        val symptomOptions = listOf(
            "Cramps", "Fatigue", "Bloating",
            "Headache", "Back pain", "Body aches",
            "Low energy", "Mood changes", "Irritability",
            "Food cravings", "Nausea", "Breast tenderness"
        )

        val symptomButtons = mutableMapOf<String, android.widget.TextView>()

        fun makeCard(): LinearLayout {
            return vertical().apply {
                setPadding(dp(16), dp(16), dp(16), dp(16))
                background = background(white, 18, lavender)
            }
        }

        fun sectionTitle(
            parent: LinearLayout,
            title: String,
            subtitle: String? = null
        ) {
            label(parent, title, 19f, plum, true)
            if (subtitle != null) {
                addSpace(parent, 5)
                label(parent, subtitle, 13f, muted)
            }
        }

        fun formatDate(calendar: java.util.Calendar): String {
            return displayFormatter.format(calendar.time)
        }

        // HEADER
        label(content, "YOUR WELLNESS", 11f, plum, true)
        addSpace(content, 8)
        label(content, "Your Cycle", 29f, plum, true)
        addSpace(content, 6)

        label(
            content,
            "Understand your cycle, track symptoms and discover patterns.",
            14f,
            muted
        )

        addSpace(content, 22)

        // CYCLE OVERVIEW
        val overview = vertical().apply {
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = background(plum, 20)
        }

        label(overview, "YOUR CURRENT CYCLE", 11f, white, true)
        addSpace(overview, 10)

        val cycleDay = when {
            lastPeriodCalendar == null -> "Not set"
            daysPassed == null || daysPassed < 0 -> "Tracking"
            cycleLength <= 0 -> "Tracking"
            else -> "Day ${(daysPassed % cycleLength) + 1}"
        }

        label(overview, cycleDay, 31f, white, true)
        addSpace(overview, 5)

        label(
            overview,
            when {
                lastPeriodCalendar == null ->
                    "Add your last period date to begin tracking."
                cycleIsIrregular ->
                    "Your cycle is marked as irregular. Predictions may be less reliable."
                else ->
                    "Your cycle day is an estimate based on your last period."
            },
            13f,
            white
        )

        addSpace(overview, 14)

        val overviewDetails = horizontal()

        val periodInfo = vertical().apply {
            label(this, "PERIOD LENGTH", 10f, white, true)
            addSpace(this, 4)
            label(this, "$periodDuration days", 16f, white, true)
        }

        val cycleInfo = vertical().apply {
            label(this, "USUAL CYCLE", 10f, white, true)
            addSpace(this, 4)
            label(
                this,
                if (cycleIsIrregular) "Irregular" else "$cycleLength days",
                16f,
                white,
                true
            )
        }

        overviewDetails.addView(
            periodInfo,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        overviewDetails.addView(
            cycleInfo,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        overview.addView(overviewDetails)
        content.addView(overview)

        addSpace(content, 22)

        // CALENDAR
        val calendarCard = makeCard()

        sectionTitle(
            calendarCard,
            "Your calendar",
            "Track actual period days and view estimated dates."
        )

        addSpace(calendarCard, 12)

        val displayedMonth = normalisedCalendar(
            java.util.Calendar.getInstance()
        ).apply {
            set(java.util.Calendar.DAY_OF_MONTH, 1)
        }

        val monthHeader = horizontal().apply {
            gravity = Gravity.CENTER_VERTICAL
        }

        val previousButton = android.widget.TextView(this).apply {
            text = "‹"
            textSize = 30f
            gravity = Gravity.CENTER
            setTextColor(plum)
        }

        val monthTitle = android.widget.TextView(this).apply {
            textSize = 17f
            gravity = Gravity.CENTER
            setTextColor(plum)
            setTypeface(null, android.graphics.Typeface.BOLD)
        }

        val nextButton = android.widget.TextView(this).apply {
            text = "›"
            textSize = 30f
            gravity = Gravity.CENTER
            setTextColor(plum)
        }

        monthHeader.addView(
            previousButton,
            LinearLayout.LayoutParams(dp(42), dp(42))
        )

        monthHeader.addView(
            monthTitle,
            LinearLayout.LayoutParams(0, dp(42), 1f)
        )

        monthHeader.addView(
            nextButton,
            LinearLayout.LayoutParams(dp(42), dp(42))
        )

        calendarCard.addView(monthHeader)

        val weekdays = horizontal()

        listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach {
            val day = android.widget.TextView(this).apply {
                text = it
                textSize = 11f
                gravity = Gravity.CENTER
                setTextColor(muted)
                setTypeface(null, android.graphics.Typeface.BOLD)
            }

            weekdays.addView(
                day,
                LinearLayout.LayoutParams(0, dp(34), 1f)
            )
        }

        calendarCard.addView(weekdays)

        val calendarGrid = vertical()
        calendarCard.addView(calendarGrid)

        fun renderCalendar() {
            calendarGrid.removeAllViews()

            monthTitle.text = java.text.SimpleDateFormat(
                "MMMM yyyy",
                java.util.Locale.getDefault()
            ).format(displayedMonth.time)

            val firstDay = displayedMonth.clone() as java.util.Calendar
            firstDay.set(java.util.Calendar.DAY_OF_MONTH, 1)

            val emptyDays = (
                    firstDay.get(java.util.Calendar.DAY_OF_WEEK) + 5
                    ) % 7

            val daysInMonth = firstDay.getActualMaximum(
                java.util.Calendar.DAY_OF_MONTH
            )

            val totalCells = ((emptyDays + daysInMonth + 6) / 7) * 7

            for (week in 0 until totalCells step 7) {
                val row = horizontal()

                for (column in 0..6) {
                    val index = week + column
                    val dayNumber = index - emptyDays + 1
                    val cell = android.widget.FrameLayout(this)

                    if (dayNumber in 1..daysInMonth) {
                        val cellDate = firstDay.clone() as java.util.Calendar
                        cellDate.set(java.util.Calendar.DAY_OF_MONTH, dayNumber)

                        val dateKey = dateFormatter.format(cellDate.time)

                        val isToday =
                            dateKey == dateFormatter.format(today.time)

                        val isActual = actualPeriodDates.contains(dateKey)

                        var isEstimated = false

                        if (lastPeriodCalendar != null && !cycleIsIrregular) {
                            val difference = (
                                    (cellDate.timeInMillis -
                                            lastPeriodCalendar.timeInMillis) / 86400000L
                                    ).toInt()

                            if (difference >= 0 && cycleLength > 0) {
                                isEstimated =
                                    difference % cycleLength < periodDuration
                            }
                        } else if (
                            lastPeriodCalendar != null &&
                            cycleIsIrregular
                        ) {
                            val difference = (
                                    (cellDate.timeInMillis -
                                            lastPeriodCalendar.timeInMillis) / 86400000L
                                    ).toInt()

                            isEstimated =
                                difference in 0 until periodDuration
                        }

                        val dateText = android.widget.TextView(this).apply {
                            text = dayNumber.toString()
                            textSize = 13f
                            gravity = Gravity.CENTER
                            setTextColor(darkText)

                            when {
                                isActual -> {
                                    setTextColor(Color.WHITE)
                                    background = background(
                                        Color.parseColor("#C75B78"),
                                        50
                                    )
                                }

                                isToday -> {
                                    setTextColor(Color.WHITE)
                                    background = background(plum, 50)
                                }

                                isEstimated -> {
                                    setTextColor(plum)
                                    background = background(
                                        Color.parseColor("#F3D5DB"),
                                        50
                                    )
                                }
                            }

                            setOnClickListener {
                                if (cellDate.after(today)) {
                                    Toast.makeText(
                                        this@MainActivity,
                                        "You can only log dates up to today.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    return@setOnClickListener
                                }

                                val alreadyLogged =
                                    actualPeriodDates.contains(dateKey)

                                android.app.AlertDialog.Builder(this@MainActivity)
                                    .setTitle(formatDate(cellDate))
                                    .setMessage(
                                        if (alreadyLogged) {
                                            "This date is marked as an actual period day."
                                        } else {
                                            "Would you like to mark this as an actual period day?"
                                        }
                                    )
                                    .setPositiveButton(
                                        if (alreadyLogged) "Remove mark"
                                        else "Mark period day"
                                    ) { _, _ ->

                                        val collection = periodDatesCollection

                                        if (collection == null) {
                                            Toast.makeText(
                                                this@MainActivity,
                                                "Please log in first.",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                            return@setPositiveButton
                                        }

                                        val document = collection.document(dateKey)

                                        if (alreadyLogged) {
                                            document.delete().addOnSuccessListener {
                                                actualPeriodDates.remove(dateKey)
                                                renderCalendar()

                                                Toast.makeText(
                                                    this@MainActivity,
                                                    "Period date removed.",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        } else {
                                            val data = hashMapOf<String, Any>(
                                                "date" to dateKey,
                                                "isPeriodDay" to true,
                                                "updatedAt" to
                                                        com.google.firebase.firestore.FieldValue.serverTimestamp()
                                            )

                                            document.set(data).addOnSuccessListener {
                                                actualPeriodDates.add(dateKey)
                                                renderCalendar()

                                                Toast.makeText(
                                                    this@MainActivity,
                                                    "Period date saved!",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    }
                                    .setNegativeButton("Cancel", null)
                                    .show()
                            }
                        }

                        cell.addView(
                            dateText,
                            android.widget.FrameLayout.LayoutParams(
                                dp(36),
                                dp(36),
                                Gravity.CENTER
                            )
                        )
                    }

                    row.addView(
                        cell,
                        LinearLayout.LayoutParams(0, dp(46), 1f)
                    )
                }

                calendarGrid.addView(row)
            }
        }

        previousButton.setOnClickListener {
            displayedMonth.add(java.util.Calendar.MONTH, -1)
            renderCalendar()
        }

        nextButton.setOnClickListener {
            displayedMonth.add(java.util.Calendar.MONTH, 1)
            renderCalendar()
        }

        val legend = horizontal().apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, dp(4))
        }

        fun addLegend(color: Int, title: String) {
            val item = horizontal().apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(5), 0, dp(5), 0)
            }

            val dot = View(this).apply {
                background = background(color, 50)
            }

            item.addView(
                dot,
                LinearLayout.LayoutParams(dp(9), dp(9))
            )

            val text = android.widget.TextView(this).apply {
                this.text = title
                textSize = 10f
                setTextColor(muted)
                setPadding(dp(4), 0, 0, 0)
            }

            item.addView(text)
            legend.addView(item)
        }

        addLegend(Color.parseColor("#C75B78"), "Logged")
        addLegend(Color.parseColor("#F3D5DB"), "Estimated")
        addLegend(plum, "Today")

        calendarCard.addView(legend)

        val calendarHint = android.widget.TextView(this).apply {
            text = "Tap a past or current date to mark or remove an actual period day."
            textSize = 11f
            setTextColor(muted)
            setPadding(0, dp(8), 0, 0)
        }

        calendarCard.addView(calendarHint)
        content.addView(calendarCard)

        renderCalendar()

        periodDatesCollection?.get()?.addOnSuccessListener { snapshot ->
            actualPeriodDates.clear()

            snapshot.documents.forEach { document ->
                document.getString("date")?.let {
                    actualPeriodDates.add(it)
                }
            }

            renderCalendar()
        }

        addSpace(content, 22)

        // DAILY CHECK-IN
        val symptomCard = makeCard()

        sectionTitle(
            symptomCard,
            "Daily check-in",
            "How are you feeling today? Select everything that applies."
        )

        addSpace(symptomCard, 14)

        val symptomGrid = android.widget.GridLayout(this).apply {
            columnCount = 2
        }

        // Declare the count BEFORE creating the chips.
        val selectedCount = android.widget.TextView(this).apply {
            text = "${selectedTodaySymptoms.size} symptoms selected"
            textSize = 12f
            setTextColor(muted)
        }

        symptomOptions.forEach { symptom ->

            val chip = android.widget.TextView(this).apply {
                text = if (selectedTodaySymptoms.contains(symptom)) {
                    "✓  $symptom"
                } else {
                    "＋  $symptom"
                }

                textSize = 12f
                gravity = Gravity.CENTER
                setTextColor(plum)
                setPadding(dp(6), dp(12), dp(6), dp(12))

                background = background(
                    if (selectedTodaySymptoms.contains(symptom)) {
                        Color.parseColor("#EADDEA")
                    } else {
                        Color.parseColor("#F7F1F6")
                    },
                    12
                )

                setOnClickListener {
                    if (selectedTodaySymptoms.contains(symptom)) {
                        selectedTodaySymptoms.remove(symptom)
                        text = "＋  $symptom"

                        background = background(
                            Color.parseColor("#F7F1F6"),
                            12
                        )
                    } else {
                        selectedTodaySymptoms.add(symptom)
                        text = "✓  $symptom"

                        background = background(
                            Color.parseColor("#EADDEA"),
                            12
                        )
                    }

                    setTextColor(plum)

                    selectedCount.text =
                        "${selectedTodaySymptoms.size} symptoms selected"
                }
            }

            symptomButtons[symptom] = chip

            val params = android.widget.GridLayout.LayoutParams().apply {
                width = 0
                height = -2
                columnSpec = android.widget.GridLayout.spec(
                    android.widget.GridLayout.UNDEFINED,
                    1f
                )
                setMargins(dp(4), dp(4), dp(4), dp(4))
            }

            symptomGrid.addView(chip, params)
        }

        symptomCard.addView(symptomGrid)
        addSpace(symptomCard, 12)
        symptomCard.addView(selectedCount)

        addSpace(symptomCard, 12)

        addButton(symptomCard, "Save today's check-in") {
            val currentUser = FirebaseAuth.getInstance().currentUser

            if (currentUser == null) {
                Toast.makeText(
                    this,
                    "Please log in first.",
                    Toast.LENGTH_SHORT
                ).show()
                return@addButton
            }

            val todayKey = dateFormatter.format(today.time)

            val data = hashMapOf<String, Any>(
                "date" to todayKey,
                "symptoms" to ArrayList(selectedTodaySymptoms),
                "updatedAt" to
                        com.google.firebase.firestore.FieldValue.serverTimestamp()
            )

            db.collection("users")
                .document(currentUser.uid)
                .collection("dailySymptoms")
                .document(todayKey)
                .set(data)
                .addOnSuccessListener {
                    Toast.makeText(
                        this,
                        "Today's check-in saved!",
                        Toast.LENGTH_SHORT
                    ).show()
                    showCycle()
                }
                .addOnFailureListener { error ->
                    Toast.makeText(
                        this,
                        "Could not save check-in: ${error.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
        }

        content.addView(symptomCard)

        // LOAD TODAY'S SAVED SYMPTOMS
        val todayKey = dateFormatter.format(today.time)

        symptomsCollection?.document(todayKey)?.get()
            ?.addOnSuccessListener { document ->
                selectedTodaySymptoms.clear()

                selectedTodaySymptoms.addAll(
                    (document.get("symptoms") as? List<*>)
                        ?.filterIsInstance<String>()
                        ?: emptyList()
                )

                selectedTodaySymptoms.forEach { symptom ->
                    symptomButtons[symptom]?.let { chip ->
                        chip.text = "✓  $symptom"
                        chip.background = background(
                            Color.parseColor("#EADDEA"),
                            12
                        )
                        chip.setTextColor(plum)
                    }
                }

                selectedCount.text =
                    "${selectedTodaySymptoms.size} symptoms selected"
            }

        addSpace(content, 22)


        // CYCLE ANALYSIS - BASED ON ACTUAL LOGGED PERIODS
        val analysisCard = makeCard()

        sectionTitle(
            analysisCard,
            "Cycle analysis",
            "Insights based on your recorded period dates."
        )

        addSpace(analysisCard, 14)

        val analysisGrid = android.widget.GridLayout(this).apply {
            columnCount = 2
            rowCount = 2
        }

        val analysisValues = mutableMapOf<String, android.widget.TextView>()

        fun addAnalysisItem(
            key: String,
            title: String,
            initialValue: String,
            description: String
        ) {
            val item = vertical().apply {
                setPadding(dp(12), dp(12), dp(8), dp(12))
                background = background(
                    Color.parseColor("#F8F3F7"),
                    12
                )
            }

            label(item, title.uppercase(), 10f, muted, true)
            addSpace(item, 7)

            val valueView = android.widget.TextView(this).apply {
                text = initialValue
                textSize = 19f
                setTextColor(plum)
                setTypeface(null, android.graphics.Typeface.BOLD)
            }

            analysisValues[key] = valueView
            item.addView(valueView)

            addSpace(item, 4)
            label(item, description, 11f, muted)

            val params = android.widget.GridLayout.LayoutParams().apply {
                width = 0
                height = -2
                columnSpec = android.widget.GridLayout.spec(
                    android.widget.GridLayout.UNDEFINED,
                    1f
                )
                setMargins(dp(3), dp(3), dp(3), dp(3))
            }

            analysisGrid.addView(item, params)
        }

        addAnalysisItem(
            "average",
            "Average cycle",
            "Calculating...",
            "Based on recorded period starts"
        )

        addAnalysisItem(
            "periods",
            "Recorded periods",
            "0",
            "Periods logged in your calendar"
        )

        addAnalysisItem(
            "latest",
            "Latest period",
            "Loading...",
            "Most recent recorded start date"
        )

        addAnalysisItem(
            "pattern",
            "Cycle pattern",
            "Loading...",
            "Based on recorded cycle intervals"
        )

        analysisCard.addView(analysisGrid)

        val analysisNote = android.widget.TextView(this).apply {
            text = "Record your actual period days regularly to build a more useful cycle history."
            textSize = 12f
            setTextColor(muted)
            setPadding(0, dp(10), 0, 0)
        }

        analysisCard.addView(analysisNote)
        content.addView(analysisCard)

        // CALCULATE ANALYSIS FROM FIRESTORE PERIOD DAYS
        periodDatesCollection?.get()
            ?.addOnSuccessListener { snapshot ->

                val loggedDates = snapshot.documents.mapNotNull {
                    it.getString("date")
                }.distinct().sorted()

                actualPeriodDates.clear()
                actualPeriodDates.addAll(loggedDates)
                renderCalendar()

                // Group consecutive logged dates into individual periods.
                val sortedDates = loggedDates.mapNotNull { date ->
                    try {
                        java.time.LocalDate.parse(date)
                    } catch (e: Exception) {
                        null
                    }
                }.sorted()

                val periodStarts = mutableListOf<java.time.LocalDate>()
                var previousDate: java.time.LocalDate? = null

                sortedDates.forEach { date ->
                    if (
                        previousDate == null ||
                        java.time.temporal.ChronoUnit.DAYS.between(
                            previousDate,
                            date
                        ) > 1
                    ) {
                        periodStarts.add(date)
                    }

                    previousDate = date
                }

                // Calculate the intervals between period starts.
                val cycleIntervals = mutableListOf<Long>()

                for (i in 1 until periodStarts.size) {
                    val days = java.time.temporal.ChronoUnit.DAYS.between(
                        periodStarts[i - 1],
                        periodStarts[i]
                    )

                    if (days in 15..60) {
                        cycleIntervals.add(days)
                    }
                }

                analysisValues["periods"]?.text =
                    periodStarts.size.toString()

                analysisValues["latest"]?.text =
                    periodStarts.lastOrNull()?.let {
                        it.format(
                            java.time.format.DateTimeFormatter.ofPattern(
                                "d MMM yyyy"
                            )
                        )
                    } ?: "Not recorded"

                if (cycleIntervals.isNotEmpty()) {
                    val average = cycleIntervals.average()

                    analysisValues["average"]?.text =
                        "${average.toInt()} days"

                    val variation =
                        cycleIntervals.maxOrNull()!! -
                                cycleIntervals.minOrNull()!!

                    analysisValues["pattern"]?.text =
                        if (variation <= 7) {
                            "Consistent"
                        } else {
                            "Variable"
                        }
                } else {
                    analysisValues["average"]?.text =
                        "More data needed"

                    analysisValues["pattern"]?.text =
                        "More data needed"
                }
            }
            ?.addOnFailureListener {
                analysisValues["average"]?.text = "Unavailable"
                analysisValues["periods"]?.text = "Unavailable"
                analysisValues["latest"]?.text = "Unavailable"
                analysisValues["pattern"]?.text = "Unavailable"
            }
        addSpace(content, 22)

        // FERTILITY INSIGHTS
        val fertilityCard = makeCard()

        sectionTitle(
            fertilityCard,
            "Fertility insights",
            "Estimated dates based on your cycle information."
        )

        addSpace(fertilityCard, 14)

        val fertilityWindow = vertical().apply {
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = background(
                Color.parseColor("#F8F0F5"),
                14
            )
        }

        val ovulationText = android.widget.TextView(this).apply {
            textSize = 17f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(plum)
        }

        val fertileText = android.widget.TextView(this).apply {
            textSize = 13f
            setTextColor(darkText)
        }

        val fertilityDisclaimer = android.widget.TextView(this).apply {
            textSize = 11f
            setTextColor(muted)
        }

        val predictedOvulation = java.util.Calendar.getInstance().apply {
            time = lastPeriodCalendar?.time ?: today.time
        }

        val canShowFertility = lastPeriodCalendar != null &&
                !cycleIsIrregular &&
                cycleLength in 21..45 &&
                daysPassed != null &&
                daysPassed >= 0

        if (canShowFertility) {
            predictedOvulation.time = lastPeriodCalendar!!.time

            predictedOvulation.add(
                java.util.Calendar.DAY_OF_YEAR,
                cycleLength - 14
            )

            while (predictedOvulation.before(today)) {
                predictedOvulation.add(
                    java.util.Calendar.DAY_OF_YEAR,
                    cycleLength
                )
            }

            val fertileStart =
                predictedOvulation.clone() as java.util.Calendar

            fertileStart.add(
                java.util.Calendar.DAY_OF_YEAR,
                -5
            )

            ovulationText.text =
                "Estimated ovulation: ${formatDate(predictedOvulation)}"

            fertileText.text =
                "Estimated fertile window: ${formatDate(fertileStart)} – ${formatDate(predictedOvulation)}"

            fertilityDisclaimer.text =
                "These are calendar-based estimates, not confirmed ovulation dates. They cannot determine whether pregnancy will occur or reliably prevent pregnancy."
        } else {
            ovulationText.text = "Not enough reliable data"

            fertileText.text = if (cycleIsIrregular) {
                "Fertile dates are not estimated for irregular cycles."
            } else {
                "Add your last period date and cycle information to see estimates."
            }

            fertilityDisclaimer.text =
                "Calendar predictions are approximate and cannot confirm ovulation."
        }

        fertilityWindow.addView(ovulationText)
        addSpace(fertilityWindow, 8)
        fertilityWindow.addView(fertileText)
        addSpace(fertilityWindow, 10)
        fertilityWindow.addView(fertilityDisclaimer)

        fertilityCard.addView(fertilityWindow)
        content.addView(fertilityCard)

        addSpace(content, 22)

        // RECENT CHECK-INS
        val historyCard = makeCard()

        sectionTitle(
            historyCard,
            "Recent check-ins",
            "Look back at the symptoms you've recorded."
        )

        addSpace(historyCard, 10)

        val historyContent = vertical()
        historyCard.addView(historyContent)

        fun loadSymptomHistory() {
            historyContent.removeAllViews()

            symptomsCollection?.orderBy(
                "date",
                com.google.firebase.firestore.Query.Direction.DESCENDING
            )?.limit(7)?.get()
                ?.addOnSuccessListener { snapshot ->

                    historyContent.removeAllViews()

                    if (snapshot.isEmpty) {
                        label(
                            historyContent,
                            "No check-ins saved yet. Your saved entries will appear here.",
                            12f,
                            muted
                        )
                        return@addOnSuccessListener
                    }

                    snapshot.documents.forEach { document ->
                        val date = document.getString("date") ?: ""

                        val symptoms = document.get("symptoms") as? List<*>
                            ?: emptyList<Any>()

                        val entry = vertical().apply {
                            setPadding(dp(10), dp(10), dp(10), dp(10))
                            background = background(
                                Color.parseColor("#F8F3F7"),
                                12
                            )
                        }

                        val parsedDate = try {
                            dateFormatter.parse(date)
                        } catch (e: Exception) {
                            null
                        }

                        label(
                            entry,
                            parsedDate?.let {
                                displayFormatter.format(it)
                            } ?: date,
                            13f,
                            plum,
                            true
                        )

                        addSpace(entry, 5)

                        label(
                            entry,
                            if (symptoms.isEmpty()) {
                                "No symptoms recorded"
                            } else {
                                symptoms.joinToString(" • ")
                            },
                            12f,
                            muted
                        )

                        historyContent.addView(entry)
                        addSpace(historyContent, 7)
                    }
                }
                ?.addOnFailureListener {
                    label(
                        historyContent,
                        "Could not load symptom history.",
                        12f,
                        muted
                    )
                }
        }

        content.addView(historyCard)

        loadSymptomHistory()

        addSpace(content, 18)

        // EDIT CYCLE INFORMATION
        addButton(content, "Edit cycle information", false) {
            showCycleSetup()
        }

        addSpace(content, 16)

        scroll.addView(
            content,
            android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )

        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        addBottomNavigation(root, 2)
        setContentView(root)
    }


    private fun generateAiWorkoutRecommendation(
        onComplete: (AiWorkoutPlan?) -> Unit
    ) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid

        if (uid == null) {
            Toast.makeText(
                this,
                "Please log in first.",
                Toast.LENGTH_SHORT
            ).show()

            onComplete(null)
            return
        }

        // Prevent duplicate requests.
        if (isGeneratingWorkout) {
            onComplete(null)
            return
        }

        isGeneratingWorkout = true

        val userDocument = db.collection("users").document(uid)

        userDocument.get()
            .addOnSuccessListener { profile ->

                if (!profile.exists()) {
                    isGeneratingWorkout = false

                    Toast.makeText(
                        this,
                        "Your fitness profile could not be found.",
                        Toast.LENGTH_LONG
                    ).show()

                    onComplete(null)
                    return@addOnSuccessListener
                }

                userDocument.collection("workoutSessions")
                    .whereEqualTo("completed", true)
                    .get()
                    .addOnSuccessListener { sessions ->

                        val recentWorkouts = sessions.documents
                            .sortedByDescending {
                                it.getString("date") ?: ""
                            }
                            .take(5)
                            .joinToString("\n") {
                                "${it.getString("title")} - ${it.getString("level")}"
                            }

                        val goal =
                            profile.getString("fitnessGoal")
                                ?: "General fitness"

                        val level =
                            profile.getString("fitnessLevel")
                                ?: "Beginner"

                        val duration =
                            profile.getString("workoutDuration")
                                ?: "30 minutes"

                        val activities =
                            profile.get("preferredActivities") as? List<*>
                                ?: emptyList<Any>()

                        val energy =
                            profile.getString("periodEnergy")
                                ?: "Not provided"

                        val onboardingSymptoms =
                            profile.get("periodSymptoms") as? List<*>
                                ?: emptyList<Any>()

                        val irregular =
                            profile.getBoolean("cycleIsIrregular")
                                ?: false

                        // Read the latest daily symptom check-in.
                        userDocument.collection("dailySymptoms")
                            .orderBy(
                                "date",
                                com.google.firebase.firestore.Query.Direction.DESCENDING
                            )
                            .limit(1)
                            .get()
                            .addOnCompleteListener { checkInsTask ->

                                val latestCheckIn =
                                    if (checkInsTask.isSuccessful) {
                                        checkInsTask.result?.documents?.firstOrNull()
                                    } else {
                                        null
                                    }

                                val latestCheckInSymptoms =
                                    latestCheckIn?.get("symptoms") as? List<*>

                                // Use the latest check-in when available.
                                // Otherwise, use the onboarding symptoms.
                                val symptoms =
                                    latestCheckInSymptoms ?: onboardingSymptoms

                                val checkInDate =
                                    latestCheckIn?.getString("date")
                                        ?: "No recent check-in"

                                val prompt = """
                                Create one safe, personalised fitness workout.

                                USER INFORMATION:

                                Fitness goal: $goal
                                Fitness level: $level
                                Preferred activities: $activities
                                Preferred duration: $duration
                                Recent completed workouts: $recentWorkouts

                                Self-reported energy from onboarding: $energy
                                Latest reported symptoms: $symptoms
                                Latest symptom check-in date: $checkInDate
                                Irregular cycle reported: $irregular

                                INSTRUCTIONS:

                                - Respect the user's fitness level and preferences.
                                - Avoid unnecessarily repeating recent workouts.
                                - Give priority to the latest symptom check-in
                                  rather than older onboarding symptoms.
                                - If the latest check-in contains no symptoms,
                                  do not assume the user is experiencing symptoms.
                                - Consider reported fatigue or discomfort when
                                  choosing exercise intensity.
                                - Never diagnose or make medical claims.
                                - Never assume the user's menstrual phase.
                                - Do not use cycle information to make medical
                                  or fertility predictions.
                                - Include suitable breaks and easier alternatives.
                                - Keep the workout close to the requested duration.
                                - Include between 5 and 8 exercises.
                                - Divide exercises into Warm-up, Main workout
                                  and Cool-down.
                                - Give clear, beginner-friendly instructions.
                                - Avoid extreme or unsafe exercise recommendations.

                                Return ONLY valid JSON.
                                Do not include Markdown code fences.

                                Use exactly this structure:

                                {
                                  "title": "Workout name",
                                  "description": "Short workout description",
                                  "durationMinutes": 30,
                                  "intensity": "Moderate",
                                  "explanation": "Why this workout was recommended",
                                  "exercises": [
                                    {
                                      "section": "Warm-up",
                                      "name": "Marching in place",
                                      "instructions": "Move gently for 2 minutes."
                                    },
                                    {
                                      "section": "Main workout",
                                      "name": "Bodyweight squats",
                                      "instructions": "Perform 2 comfortable sets of 8 repetitions."
                                    },
                                    {
                                      "section": "Cool-down",
                                      "name": "Gentle stretching",
                                      "instructions": "Stretch comfortably for 3 minutes."
                                    }
                                  ]
                                }
                            """.trimIndent()

                                val generationConfig = generationConfig {
                                    thinkingConfig = thinkingConfig {
                                        thinkingLevel = ThinkingLevel.LOW
                                    }
                                }

                                val model = Firebase.ai(
                                    backend = GenerativeBackend.googleAI()
                                ).generativeModel(
                                    modelName = "gemini-4-hydrogen",
                                    generationConfig = generationConfig
                                )

                                lifecycleScope.launch {
                                    try {
                                        val response = model.generateContent(prompt)

                                        val rawText = response.text
                                            ?: throw Exception("Empty Gemini response.")

                                        // Extract JSON even if extra formatting appears.
                                        val startIndex = rawText.indexOf("{")
                                        val endIndex = rawText.lastIndexOf("}")

                                        if (startIndex == -1 || endIndex <= startIndex) {
                                            throw Exception("Invalid response format.")
                                        }

                                        val jsonText = rawText.substring(
                                            startIndex,
                                            endIndex + 1
                                        )

                                        val json = org.json.JSONObject(jsonText)

                                        val exerciseArray =
                                            json.getJSONArray("exercises")

                                        val exercises =
                                            mutableListOf<AiWorkoutExercise>()

                                        for (i in 0 until exerciseArray.length()) {
                                            val exercise =
                                                exerciseArray.getJSONObject(i)

                                            val section =
                                                exercise.getString("section")

                                            val name =
                                                exercise.getString("name").trim()

                                            val instructions =
                                                exercise.getString("instructions").trim()

                                            if (
                                                section !in listOf(
                                                    "Warm-up",
                                                    "Main workout",
                                                    "Cool-down"
                                                ) ||
                                                name.isBlank() ||
                                                instructions.isBlank()
                                            ) {
                                                throw Exception(
                                                    "The generated exercise details were incomplete."
                                                )
                                            }

                                            exercises.add(
                                                AiWorkoutExercise(
                                                    section = section,
                                                    name = name,
                                                    instructions = instructions
                                                )
                                            )
                                        }

                                        if (exercises.size !in 5..8) {
                                            throw Exception(
                                                "The workout did not contain the expected number of exercises."
                                            )
                                        }

                                        val durationMinutes =
                                            json.getInt("durationMinutes")

                                        if (durationMinutes !in 5..120) {
                                            throw Exception(
                                                "The generated workout duration was invalid."
                                            )
                                        }

                                        val plan = AiWorkoutPlan(
                                            title = json.getString("title").trim(),
                                            description = json.getString("description").trim(),
                                            durationMinutes = durationMinutes,
                                            intensity = json.getString("intensity").trim(),
                                            explanation = json.getString("explanation").trim(),
                                            exercises = exercises
                                        )

                                        if (
                                            plan.title.isBlank() ||
                                            plan.description.isBlank() ||
                                            plan.intensity.isBlank() ||
                                            plan.explanation.isBlank()
                                        ) {
                                            throw Exception(
                                                "Some workout details were missing."
                                            )
                                        }

                                        currentAiWorkoutPlan = plan
                                        isGeneratingWorkout = false

                                        onComplete(plan)

                                    } catch (error: Exception) {

                                        isGeneratingWorkout = false

                                        val errorMessage =
                                            error.message ?: ""

                                        val friendlyMessage = when {
                                            errorMessage.contains(
                                                "RESOURCE_EXHAUSTED",
                                                ignoreCase = true
                                            ) ||
                                                    errorMessage.contains(
                                                        "quota",
                                                        ignoreCase = true
                                                    ) ||
                                                    errorMessage.contains(
                                                        "429",
                                                        ignoreCase = true
                                                    ) ->
                                                "AI request limit reached. Please wait a little and try again."

                                            errorMessage.contains(
                                                "overloaded",
                                                ignoreCase = true
                                            ) ||
                                                    errorMessage.contains(
                                                        "503",
                                                        ignoreCase = true
                                                    ) ->
                                                "Gemini is temporarily busy. Please wait a moment and try again."

                                            errorMessage.contains(
                                                "network",
                                                ignoreCase = true
                                            ) ->
                                                "Please check your internet connection and try again."

                                            errorMessage.contains(
                                                "Invalid response",
                                                ignoreCase = true
                                            ) ||
                                                    errorMessage.contains(
                                                        "generated",
                                                        ignoreCase = true
                                                    ) ||
                                                    errorMessage.contains(
                                                        "incomplete",
                                                        ignoreCase = true
                                                    ) ||
                                                    errorMessage.contains(
                                                        "Empty Gemini",
                                                        ignoreCase = true
                                                    ) ->
                                                "The AI could not create a valid workout. Please try again."

                                            else ->
                                                "Something went wrong while generating your workout. Please try again."
                                        }

                                        Toast.makeText(
                                            this@MainActivity,
                                            "AI Error: ${error.localizedMessage ?: error.javaClass.simpleName}",
                                            Toast.LENGTH_LONG
                                        ).show()

                                        onComplete(null)
                                    }
                                }
                            }
                    }
                    .addOnFailureListener {

                        isGeneratingWorkout = false

                        Toast.makeText(
                            this,
                            "Could not load workout history. Please try again.",
                            Toast.LENGTH_LONG
                        ).show()

                        onComplete(null)
                    }
            }
            .addOnFailureListener {

                isGeneratingWorkout = false

                Toast.makeText(
                    this,
                    "Could not load your fitness profile. Please try again.",
                    Toast.LENGTH_LONG
                ).show()

                onComplete(null)
            }
    }


    private fun addAiRecommendationCard(parent: LinearLayout) {

        val card = vertical().apply {
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = background(plum, 24)
        }

        fun renderPlan(
            plan: AiWorkoutPlan?,
            loading: Boolean = false,
            errorMessage: String? = null
        ) {

            card.removeAllViews()

            label(card, "✦  AI · MADE FOR YOU", 11f, lavender, true)
            addSpace(card, 12)

            if (loading) {

                label(card, "Creating your workout...", 21f, white)
                addSpace(card, 8)

                label(
                    card,
                    "Gemini is preparing a workout based on your preferences and recent activity.",
                    13f,
                    lavender
                )

                addSpace(card, 18)

                val progressBar = android.widget.ProgressBar(this)
                progressBar.isIndeterminate = true

                card.addView(
                    progressBar,
                    LinearLayout.LayoutParams(
                        dp(40),
                        dp(40)
                    )
                )

                addSpace(card, 12)

                label(
                    card,
                    "Please wait. This can take a little while.",
                    12f,
                    lavender
                )

                return
            }

            if (plan == null) {

                label(card, "Your daily workout", 23f, white)
                addSpace(card, 8)

                label(
                    card,
                    errorMessage
                        ?: "Get a workout recommendation based on your fitness profile and recent activity.",
                    13f,
                    lavender
                )

                addSpace(card, 16)

                addButton(card, "Generate my workout") {

                    if (isGeneratingWorkout) {
                        return@addButton
                    }

                    renderPlan(null, loading = true)

                    val handler = android.os.Handler(
                        android.os.Looper.getMainLooper()
                    )

                    var requestTimedOut = false

                    val timeoutRunnable = Runnable {

                        requestTimedOut = true

                        isGeneratingWorkout = false

                        renderPlan(
                            null,
                            errorMessage = "The AI is taking longer than expected. Please check your connection and try again."
                        )
                    }

                    // Prevent the loading screen from staying indefinitely.
                    handler.postDelayed(
                        timeoutRunnable,
                        90_000L
                    )

                    generateAiWorkoutRecommendation { result ->

                        handler.removeCallbacks(timeoutRunnable)

                        // Ignore a response from a request that already timed out.
                        if (requestTimedOut) {
                            return@generateAiWorkoutRecommendation
                        }

                        renderPlan(result)
                    }
                }

                return
            }

            label(card, plan.title, 25f, white)
            addSpace(card, 8)

            label(card, plan.description, 13f, lavender)
            addSpace(card, 14)

            label(
                card,
                "◷  ${plan.durationMinutes} min     ♡  ${plan.intensity}",
                13f,
                white
            )

            addSpace(card, 14)

            label(card, "WHY THIS WORKOUT?", 11f, lavender, true)
            addSpace(card, 5)

            label(card, plan.explanation, 13f, lavender)

            addSpace(card, 18)

            addButton(card, "▷  Start Workout") {

                showWorkoutSession(
                    plan.title,
                    plan.description,
                    "${plan.durationMinutes} min",
                    plan.intensity,
                    plan.exercises
                )
            }

            addSpace(card, 8)

            addButton(
                card,
                "Generate another recommendation",
                false
            ) {

                currentAiWorkoutPlan = null
                renderPlan(null)
            }
        }

        renderPlan(currentAiWorkoutPlan)

        parent.addView(card)
    }

    private fun showHome() {

        val root = startPage()

        root.setPadding(
            dp(20),
            root.paddingTop + dp(40),
            dp(20),
            root.paddingBottom
        )

        // Scrollable dashboard content
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
        }

        val content = vertical()

        // Header
        val currentDate = SimpleDateFormat(
            "EEEE, d MMMM",
            Locale.getDefault()
        ).format(Date()).uppercase(Locale.getDefault())

        val userName = FirebaseAuth.getInstance()
            .currentUser?.displayName
            ?: FirebaseAuth.getInstance()
                .currentUser?.email?.substringBefore("@")
            ?: "there"

        val hour = java.util.Calendar.getInstance()
            .get(java.util.Calendar.HOUR_OF_DAY)

        val greeting = when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }

        label(content, currentDate, 11f, muted, true)
        addSpace(content, 6)

        label(content, "$greeting, $userName. ♡", 27f, plum)
        addSpace(content, 18)


        // Cycle overview card
        val phase = vertical().apply {
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = background(sage, 18)

            setOnClickListener {
                showCycleSetup()
            }
        }

        label(phase, "☘  YOUR CYCLE", 12f, plum, true)
        addSpace(phase, 8)

        if (selectedLastPeriodDate.isEmpty()) {

            label(
                phase,
                "Set up your cycle tracking",
                19f,
                plum,
                true
            )

            addSpace(phase, 6)

            label(
                phase,
                "Add your last period date to see your estimated cycle information.",
                13f,
                Color.rgb(86, 108, 81)
            )

        } else if (cycleIsIrregular) {

            label(
                phase,
                "Your cycle is individual ♡",
                19f,
                plum,
                true
            )

            addSpace(phase, 6)

            label(
                phase,
                "You've indicated that your cycle is irregular. We'll avoid estimating a cycle phase.",
                13f,
                Color.rgb(86, 108, 81)
            )

        } else {

            val dateFormat = java.text.SimpleDateFormat(
                "dd / MM / yyyy",
                java.util.Locale.getDefault()
            )

            val lastPeriodDate = dateFormat.parse(selectedLastPeriodDate)

            if (lastPeriodDate != null) {

                val today = java.util.Calendar.getInstance()
                val startDate = java.util.Calendar.getInstance()

                startDate.time = lastPeriodDate

                today.set(
                    java.util.Calendar.HOUR_OF_DAY, 0
                )
                today.set(
                    java.util.Calendar.MINUTE, 0
                )
                today.set(
                    java.util.Calendar.SECOND, 0
                )
                today.set(
                    java.util.Calendar.MILLISECOND, 0
                )

                startDate.set(
                    java.util.Calendar.HOUR_OF_DAY, 0
                )
                startDate.set(
                    java.util.Calendar.MINUTE, 0
                )
                startDate.set(
                    java.util.Calendar.SECOND, 0
                )
                startDate.set(
                    java.util.Calendar.MILLISECOND, 0
                )

                val daysPassed = (
                        (today.timeInMillis - startDate.timeInMillis) /
                                (24 * 60 * 60 * 1000)
                        ).toInt()

                val cycleDay = (daysPassed % cycleLength) + 1

                val phaseName = when {
                    cycleDay <= periodDuration -> "Menstrual phase"
                    cycleDay < cycleLength - 14 -> "Follicular phase"
                    cycleDay <= cycleLength - 12 -> "Estimated ovulation window"
                    else -> "Luteal phase"
                }

                label(
                    phase,
                    phaseName,
                    20f,
                    plum,
                    true
                )

                addSpace(phase, 6)

                label(
                    phase,
                    "Estimated cycle day $cycleDay",
                    13f,
                    Color.rgb(86, 108, 81)
                )
            }
        }

        addSpace(phase, 10)

        label(
            phase,
            "Tap to update your cycle details →",
            12f,
            Color.rgb(86, 108, 81)
        )

        content.addView(phase)

        addSpace(content, 18)

        // AI workout recommendation
        addAiRecommendationCard(content)

        addSpace(content, 18)


        // Why this workout?
        label(content, "✧  Why this workout?", 16f, plum, true)
        addSpace(content, 6)

        label(
            content,
            "Your plan reflects your selected goal, experience " +
                    "and preferences. Cycle information is an estimate, " +
                    "not a medical assessment.",
            13f,
            muted
        )

        addSpace(content, 18)


// Weekly progress card
        val progress = vertical().apply {
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = background(white, 18, lavender)
        }

        label(progress, "Your week so far", 15f, darkText, true)
        addSpace(progress, 6)

        val weeklySummary = text(
            "Loading your progress...",
            13f,
            muted,
            false
        )

        progress.addView(weeklySummary)
        addSpace(progress, 8)

        val bar = View(this).apply {
            background = background(plum, 8)
        }

        progress.addView(
            bar,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(7)
            )
        )

        addSpace(progress, 8)

        val latestSummary = text(
            "Loading latest workout...",
            12f,
            muted,
            false
        )

        progress.addView(latestSummary)

        content.addView(progress)

// Load actual workout progress from Firestore
        val uid = FirebaseAuth.getInstance().currentUser?.uid

        if (uid != null) {

            db.collection("users")
                .document(uid)
                .collection("workoutSessions")
                .whereEqualTo("completed", true)
                .get()
                .addOnSuccessListener { result ->

                    val today = java.time.LocalDate.now()

                    val weekStart = today.with(
                        java.time.temporal.TemporalAdjusters
                            .previousOrSame(java.time.DayOfWeek.MONDAY)
                    )

                    val weekEnd = weekStart.plusDays(6)

                    val sessions = result.documents.sortedByDescending {
                        it.getString("date") ?: ""
                    }

                    val weeklySessions = sessions.filter { document ->

                        val dateString = document.getString("date")

                        try {
                            val sessionDate =
                                java.time.LocalDate.parse(dateString)

                            !sessionDate.isBefore(weekStart) &&
                                    !sessionDate.isAfter(weekEnd)

                        } catch (e: Exception) {
                            false
                        }
                    }

                    val sessionCount = weeklySessions.size

                    val totalMinutes = weeklySessions.sumOf {
                        (it.getLong("durationMinutes") ?: 0L).toInt()
                    }

                    weeklySummary.text =
                        "$sessionCount of 3 sessions completed · $totalMinutes minutes"

                    val progressRatio =
                        (sessionCount.toFloat() / 3f).coerceIn(0f, 1f)

                    bar.post {

                        val availableWidth =
                            progress.width -
                                    progress.paddingLeft -
                                    progress.paddingRight

                        val params = bar.layoutParams
                        params.width =
                            (availableWidth * progressRatio).toInt()

                        bar.layoutParams = params
                    }

                    val latest = sessions.firstOrNull()

                    if (latest != null) {

                        val latestTitle =
                            latest.getString("title") ?: "Workout"

                        val latestMinutes =
                            latest.getLong("durationMinutes") ?: 0L

                        latestSummary.text =
                            "Latest: $latestTitle · $latestMinutes min"

                    } else {

                        latestSummary.text =
                            "No completed workouts yet. Start moving today!"
                    }
                }
                .addOnFailureListener {

                    weeklySummary.text = "Unable to load weekly progress."
                    latestSummary.text = "Please check your connection."
                }

        } else {

            weeklySummary.text = "Please log in to view your progress."
            latestSummary.text = "Your workout history will appear here."
        }


        // Put dashboard content inside ScrollView
        scroll.addView(
            content,
            android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )

        // Scroll area fills remaining screen
        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        // Fixed bottom navigation
        addBottomNavigation(root, 0)

        setContentView(root)
    }


    private fun showWorkout() {

        val root = startPage()

        val scroll = ScrollView(this)
        val content = vertical().apply {
            setPadding(dp(20), dp(44), dp(20), dp(20))
        }

        label(content, "YOUR MOVEMENT", 12f, muted, true)
        addSpace(content, 10)

        label(content, "Workouts", 32f, plum)
        addSpace(content, 6)

        label(
            content,
            "Find movement that feels right for you.",
            14f,
            muted
        )

        addSpace(content, 24)

        // AI-generated daily workout
        addAiRecommendationCard(content)

        addSpace(content, 26)


// Workout search and filters
        label(content, "Find a workout", 20f, plum, true)
        addSpace(content, 6)

        label(
            content,
            "Search by workout name or choose a category.",
            13f,
            muted
        )

        addSpace(content, 14)

// Search bar
        val searchInput = EditText(this).apply {
            hint = "Search workouts..."
            textSize = 14f
            setTextColor(darkText)
            setHintTextColor(muted)
            setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_TEXT
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = background(white, 16, lavender)
        }

        content.addView(
            searchInput,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(52)
            )
        )

        addSpace(content, 14)

// Workout categories
        val categories = listOf(
            "All",
            "Strength",
            "Cardio",
            "Pilates",
            "Yoga",
            "Stretching"
        )

        var selectedFilter = "All"

        val filterScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
        }

        val filterRow = horizontal()
        filterScroll.addView(filterRow)

        content.addView(filterScroll)
        addSpace(content, 20)

        label(content, "Recommended sessions", 20f, plum, true)
        addSpace(content, 14)

        val workoutResults = vertical()
        content.addView(workoutResults)

// Workout data
        val workouts = listOf(
            listOf(
                "Full Body Strength",
                "Build strength with a balanced full-body session.",
                "30 min",
                "Moderate",
                "Strength"
            ),
            listOf(
                "Pilates Flow",
                "A controlled session focusing on balance and movement.",
                "20 min",
                "Beginner",
                "Pilates"
            ),
            listOf(
                "Gentle Yoga",
                "Relaxed movements and mindful stretching.",
                "15 min",
                "Beginner",
                "Yoga"
            ),
            listOf(
                "Cardio Energy",
                "An energising cardio session.",
                "25 min",
                "Intermediate",
                "Cardio"
            ),
            listOf(
                "Stretch & Reset",
                "A gentle session focused on flexibility and mobility.",
                "15 min",
                "Beginner",
                "Stretching"
            )
        )

        // Display matching workouts
        fun renderWorkoutResults() {
            workoutResults.removeAllViews()

            val query = searchInput.text.toString().trim()

            val filteredWorkouts = workouts.filter { workout ->
                val matchesSearch = workout.joinToString(" ")
                    .contains(query, ignoreCase = true)

                val matchesCategory =
                    selectedFilter == "All" ||
                            workout[4].equals(selectedFilter, ignoreCase = true)

                matchesSearch && matchesCategory
            }

            if (filteredWorkouts.isEmpty()) {
                label(
                    workoutResults,
                    "No workouts found. Try another search.",
                    14f,
                    muted
                )
                return
            }

            filteredWorkouts.forEach { workout ->
                val title = workout[0]
                val description = workout[1]
                val duration = workout[2]
                val level = workout[3]

                val card = vertical().apply {
                    setPadding(dp(16), dp(15), dp(16), dp(15))
                    background = background(white, 18, lavender)
                }

                label(card, title, 18f, plum, true)
                addSpace(card, 6)

                label(card, description, 13f, muted)
                addSpace(card, 10)

                label(
                    card,
                    "$duration  ·  $level",
                    12f,
                    muted,
                    true
                )

                addSpace(card, 12)

                addButton(card, "Preview workout") {
                    showWorkoutSession(
                        title,
                        description,
                        duration,
                        level
                    )
                }

                workoutResults.addView(card)
                addSpace(workoutResults, 12)
            }
        }

        // Draw category filter chips
        fun renderWorkoutFilters() {
            filterRow.removeAllViews()

            categories.forEach { category ->
                val filterChip = text(
                    category,
                    13f,
                    if (selectedFilter == category) white else plum,
                    true
                ).apply {
                    gravity = Gravity.CENTER
                    setPadding(dp(15), dp(10), dp(15), dp(10))
                    background = background(
                        if (selectedFilter == category) plum else sage,
                        20
                    )

                    setOnClickListener {
                        selectedFilter = category
                        renderWorkoutFilters()
                        renderWorkoutResults()
                    }
                }

                filterRow.addView(
                    filterChip,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        dp(40)
                    ).apply {
                        marginEnd = dp(8)
                    }
                )
            }
        }

// Update results while typing
        searchInput.addTextChangedListener(
            object : android.text.TextWatcher {
                override fun beforeTextChanged(
                    s: CharSequence?,
                    start: Int,
                    count: Int,
                    after: Int
                ) {}

                override fun onTextChanged(
                    s: CharSequence?,
                    start: Int,
                    before: Int,
                    count: Int
                ) {
                    renderWorkoutResults()
                }

                override fun afterTextChanged(s: android.text.Editable?) {}
            }
        )

        renderWorkoutFilters()
        renderWorkoutResults()

        scroll.addView(content)

        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        addBottomNavigation(root, 1)

        setContentView(root)
    }



    private fun showWorkoutSession(
        title: String,
        description: String,
        duration: String,
        level: String,
        exercises: List<AiWorkoutExercise> = emptyList()
    ) {

        val root = startPage()
        root.setPadding(dp(20), dp(24), dp(20), dp(20))

        val scrollView = android.widget.ScrollView(this)

        val content = vertical()
        content.setPadding(0, 16, 0, dp(20))

        label(content, "YOUR SESSION", 12f, muted, true)
        addSpace(content, 14)

        label(content, title, 30f, plum)
        addSpace(content, 10)

        label(content, description, 15f, muted)
        addSpace(content, 24)

        val detailsCard = vertical().apply {
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = background(sage, 20)
        }

        label(detailsCard, "WORKOUT DETAILS", 12f, plum, true)
        addSpace(detailsCard, 16)

        label(detailsCard, "Duration: $duration", 15f, plum)
        addSpace(detailsCard, 10)

        label(detailsCard, "Intensity: $level", 15f, plum)
        addSpace(detailsCard, 10)

        label(
            detailsCard,
            "Move at a comfortable pace and take breaks whenever needed.",
            13f,
            muted
        )

        content.addView(detailsCard)
        addSpace(content, 24)

        if (exercises.isNotEmpty()) {

            label(content, "YOUR EXERCISES", 13f, plum, true)
            addSpace(content, 14)

            val groupedExercises = exercises.groupBy { it.section }

            val sectionOrder = listOf(
                "Warm-up",
                "Main workout",
                "Cool-down"
            )

            for (section in sectionOrder) {

                val sectionExercises = groupedExercises[section]
                    ?: continue

                label(content, section.uppercase(), 12f, plum, true)
                addSpace(content, 10)

                for ((index, exercise) in sectionExercises.withIndex()) {

                    val exerciseCard = vertical().apply {
                        setPadding(dp(16), dp(14), dp(16), dp(14))
                        background = background(white, 16)
                    }

                    label(
                        exerciseCard,
                        "${index + 1}. ${exercise.name}",
                        16f,
                        darkText,
                        true
                    )

                    addSpace(exerciseCard, 6)

                    label(
                        exerciseCard,
                        exercise.instructions,
                        13f,
                        muted
                    )

                    content.addView(exerciseCard)
                    addSpace(content, 10)
                }

                addSpace(content, 12)
            }

        } else {

            label(content, "No exercise breakdown is available for this session.", 14f, muted)
        }

        addSpace(content, 12)

        label(
            content,
            "When you finish your session, tap the button below to record your progress.",
            14f,
            muted
        )

        scrollView.addView(content)

        root.addView(
            scrollView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        addButton(root, "Mark workout as completed") {

            val uid = FirebaseAuth.getInstance().currentUser?.uid

            if (uid == null) {

                Toast.makeText(
                    this,
                    "Please log in first.",
                    Toast.LENGTH_SHORT
                ).show()

                return@addButton
            }

            val durationMinutes =
                duration.substringBefore(" ").toIntOrNull() ?: 0

            val session = hashMapOf<String, Any>(
                "title" to title,
                "description" to description,
                "durationMinutes" to durationMinutes,
                "level" to level,
                "completed" to true,
                "date" to java.time.LocalDate.now().toString(),
                "completedAt" to
                        com.google.firebase.firestore.FieldValue.serverTimestamp()
            )

            db.collection("users")
                .document(uid)
                .collection("workoutSessions")
                .document()
                .set(session)
                .addOnSuccessListener {

                    Toast.makeText(
                        this,
                        "Workout saved successfully!",
                        Toast.LENGTH_SHORT
                    ).show()

                    showWorkout()
                }
                .addOnFailureListener { error ->

                    Toast.makeText(
                        this,
                        "Could not save workout: ${error.localizedMessage}",
                        Toast.LENGTH_LONG
                    ).show()
                }
        }

        addButton(root, "Back to Workouts", false) {
            showWorkout()
        }

        setContentView(root)
    }


    private fun showProgress() {

        val root = startPage()

        val scroll = ScrollView(this).apply {
            isFillViewport = true
        }

        val content = vertical().apply {
            setPadding(dp(20), dp(44), dp(20), dp(20))
        }

        label(content, "YOUR ACTIVITY", 12f, muted, true)
        addSpace(content, 10)

        label(content, "Progress", 32f, plum)
        addSpace(content, 6)

        label(content, "Your activity at a glance.", 14f, muted)
        addSpace(content, 24)

        val sessionsValue = text("Loading...", 25f, plum, true)
        content.addView(sessionsValue)
        label(content, "Workouts completed this week", 13f, muted)

        addSpace(content, 18)

        val minutesValue = text("Loading...", 25f, plum, true)
        content.addView(minutesValue)
        label(content, "Minutes completed this week", 13f, muted)

        addSpace(content, 18)

        val goalValue = text("0 / 3", 25f, plum, true)
        content.addView(goalValue)
        label(content, "Weekly workout goal", 13f, muted)

        addSpace(content, 18)



        label(content, "Your recent workouts", 19f, plum, true)
        addSpace(content, 12)

        val recentWorkouts = vertical()
        content.addView(recentWorkouts)

        scroll.addView(content)

        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        addBottomNavigation(root, 3)

        setContentView(root)

        val uid = FirebaseAuth.getInstance().currentUser?.uid

        if (uid == null) {
            sessionsValue.text = "—"
            minutesValue.text = "—"
            goalValue.text = "—"

            label(
                recentWorkouts,
                "Please log in to view your workout history.",
                14f,
                muted
            )
            return
        }

        db.collection("users")
            .document(uid)
            .collection("workoutSessions")
            .whereEqualTo("completed", true)
            .get()
            .addOnSuccessListener { result ->

                val sessions = result.documents.sortedByDescending {
                    it.getString("date") ?: ""
                }

                val today = java.time.LocalDate.now()

                val weekStart = today.with(
                    java.time.temporal.TemporalAdjusters
                        .previousOrSame(java.time.DayOfWeek.MONDAY)
                )

                val weekEnd = weekStart.plusDays(6)

                val weeklySessions = sessions.filter { document ->

                    try {
                        val date = java.time.LocalDate.parse(
                            document.getString("date") ?: ""
                        )

                        !date.isBefore(weekStart) &&
                                !date.isAfter(weekEnd)

                    } catch (e: Exception) {
                        false
                    }
                }

                val totalMinutes = weeklySessions.sumOf {
                    (it.getLong("durationMinutes") ?: 0L).toInt()
                }

                sessionsValue.text = weeklySessions.size.toString()
                minutesValue.text = totalMinutes.toString()
                goalValue.text = "${weeklySessions.size.coerceAtMost(3)} / 3"

                recentWorkouts.removeAllViews()

                if (sessions.isEmpty()) {

                    label(
                        recentWorkouts,
                        "No completed workouts yet. Your completed sessions will appear here.",
                        14f,
                        muted
                    )

                } else {

                    sessions.take(10).forEach { document ->

                        val title = document.getString("title") ?: "Workout"
                        val date = document.getString("date") ?: ""
                        val duration =
                            document.getLong("durationMinutes") ?: 0L

                        val card = vertical().apply {
                            setPadding(
                                dp(15), dp(14), dp(15), dp(14)
                            )
                            background = background(white, 16, lavender)
                        }

                        label(card, title, 16f, plum, true)
                        addSpace(card, 5)

                        label(
                            card,
                            "$date  ·  $duration minutes",
                            13f,
                            muted
                        )

                        recentWorkouts.addView(card)
                        addSpace(recentWorkouts, 10)
                    }
                }
            }
            .addOnFailureListener { error ->

                sessionsValue.text = "—"
                minutesValue.text = "—"
                goalValue.text = "—"

                label(
                    recentWorkouts,
                    "Could not load progress: ${error.localizedMessage}",
                    13f,
                    muted
                )
            }
    }



    private fun showLogin() {
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(cream)
        }

        val content = vertical().apply {
            setPadding(dp(24), dp(28), dp(24), dp(28))
        }

        content.addView(
            text("HerMove", 26f, plum, true).apply {
                gravity = Gravity.CENTER
            }
        )

        addSpace(content, 34)

        label(content, "Welcome back ♡", 29f, plum, true)
        addSpace(content, 8)

        label(
            content,
            "Log in to continue your fitness journey.",
            15f,
            muted
        )

        addSpace(content, 30)

        label(content, "Email address", 15f, plum, true)
        addSpace(content, 8)

        val emailInput = EditText(this).apply {
            hint = "you@example.com"
            textSize = 15f
            maxLines = 1
            inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            setTextColor(plum)
            setHintTextColor(muted)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = background(white, 14, lavender)
        }

        content.addView(
            emailInput,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(54)
            )
        )

        addSpace(content, 20)

        label(content, "Password", 15f, plum, true)
        addSpace(content, 8)

        val passwordInput = EditText(this).apply {
            hint = "Enter your password"
            textSize = 15f
            maxLines = 1
            inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_VARIATION_PASSWORD
            setTextColor(plum)
            setHintTextColor(muted)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = background(white, 14, lavender)
        }

        content.addView(
            passwordInput,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(54)
            )
        )

        addSpace(content, 28)

        // Login button
        addButton(content, "Log In") {
            val email = emailInput.text.toString().trim()
            val password = passwordInput.text.toString()

            when {
                email.isEmpty() -> {
                    emailInput.error = "Enter your email"
                    emailInput.requestFocus()
                }

                !android.util.Patterns.EMAIL_ADDRESS
                    .matcher(email).matches() -> {
                    emailInput.error = "Enter a valid email"
                    emailInput.requestFocus()
                }

                password.isEmpty() -> {
                    passwordInput.error = "Enter your password"
                    passwordInput.requestFocus()
                }

                else -> {
                    FirebaseAuth.getInstance()
                        .signInWithEmailAndPassword(email, password)
                        .addOnCompleteListener { task ->

                            if (task.isSuccessful) {

                                val user = FirebaseAuth.getInstance().currentUser

                                if (user == null) {
                                    Toast.makeText(
                                        this@MainActivity,
                                        "Unable to load your account.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                    return@addOnCompleteListener
                                }

                                db.collection("users")
                                    .document(user.uid)
                                    .get()
                                    .addOnSuccessListener { document ->

                                        if (!document.exists()) {
                                            Toast.makeText(
                                                this@MainActivity,
                                                "Your profile is incomplete. Please contact support.",
                                                Toast.LENGTH_LONG
                                            ).show()
                                            FirebaseAuth.getInstance().signOut()
                                            showWelcome()
                                            return@addOnSuccessListener
                                        }

                                        selectedGoal = document.getString("fitnessGoal") ?: "Strength"
                                        selectedLevel = document.getString("fitnessLevel") ?: "Intermediate"
                                        selectedDuration = document.getString("workoutDuration") ?: "30 minutes"

                                        selectedActivities.clear()
                                        selectedActivities.addAll(
                                            (document.get("preferredActivities") as? List<*>)
                                                ?.filterIsInstance<String>()
                                                ?: listOf("Strength", "Pilates")
                                        )

                                        selectedLastPeriodDate =
                                            document.getString("lastPeriodDate") ?: ""

                                        cycleIsIrregular =
                                            document.getBoolean("cycleIsIrregular") ?: false

                                        cycleLength =
                                            (document.getLong("cycleLength") ?: 28L).toInt()

                                        periodDuration =
                                            (document.getLong("periodDuration") ?: 5L).toInt()

                                        selectedEnergy =
                                            document.getString("periodEnergy") ?: "Moderate"

                                        selectedSymptoms.clear()
                                        selectedSymptoms.addAll(
                                            (document.get("periodSymptoms") as? List<*>)
                                                ?.filterIsInstance<String>()
                                                ?: emptyList()
                                        )

                                        val fitnessComplete =
                                            document.getBoolean("fitnessSetupComplete")
                                                ?: document.contains("fitnessGoal")

                                        val cycleComplete =
                                            document.getBoolean("cycleSetupComplete")
                                                ?: (
                                                        selectedLastPeriodDate.isNotEmpty() ||
                                                                cycleIsIrregular
                                                        )

                                        Toast.makeText(
                                            this@MainActivity,
                                            "Welcome back!",
                                            Toast.LENGTH_SHORT
                                        ).show()

                                        isInitialOnboarding = false

                                        when {
                                            !fitnessComplete -> showProfile()
                                            !cycleComplete -> showCycleSetup()
                                            else -> showHome()
                                        }
                                    }
                                    .addOnFailureListener { error ->
                                        Toast.makeText(
                                            this@MainActivity,
                                            "Could not load your profile: ${error.localizedMessage}",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }

                            } else {
                                Toast.makeText(
                                    this@MainActivity,
                                    task.exception?.localizedMessage
                                        ?: "Login failed",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                }
            }
        }

        addSpace(content, 12)

        content.addView(
            text("OR", 13f, muted).apply {
                gravity = Gravity.CENTER
            }
        )

        addSpace(content, 12)

        // Google login
        val googleButton = Button(this).apply {
            text = "Continue with Google"
            textSize = 15f
            isAllCaps = false
            setTextColor(plum)
            background = background(white, 14, lavender)

            setOnClickListener {
                signInWithGoogle()
            }
        }

        content.addView(
            googleButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(54)
            )
        )

        addSpace(content, 20)

        addButton(content, "Create Account", false) {
            showCreateAccount()
        }

        addSpace(content, 14)

        addButton(content, "Back to Welcome", false) {
            showWelcome()
        }

        addSpace(content, 18)

        content.addView(
            text(
                "Your journey, your pace. 💜",
                13f,
                muted
            ).apply {
                gravity = Gravity.CENTER
            }
        )

        scroll.addView(content)
        setContentView(scroll)
    }


    private fun showCreateAccount() {
        val root = startPage()

        val scroll = ScrollView(this).apply {
            isFillViewport = true
        }

        val content = vertical().apply {
            setPadding(dp(24), dp(30), dp(24), dp(24))
        }

        label(content, "HERMOVE", 13f, plum, true)
        addSpace(content, 28)

        label(content, "Create your account", 28f, darkText, true)
        addSpace(content, 8)

        label(
            content,
            "Your setup is ready. Create an account to save your preferences.",
            14f,
            muted
        )

        addSpace(content, 28)

        label(content, "Full name", 13f, darkText, true)

        val nameInput = EditText(this).apply {
            hint = "Enter your full name"
            textSize = 15f
            maxLines = 1
        }
        content.addView(nameInput)

        addSpace(content, 16)

        label(content, "Email address", 13f, darkText, true)

        val emailInput = EditText(this).apply {
            hint = "Enter your email"
            textSize = 15f
            maxLines = 1
            inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        }
        content.addView(emailInput)

        addSpace(content, 16)

        label(content, "Password", 13f, darkText, true)

        val passwordInput = EditText(this).apply {
            hint = "Create a password"
            textSize = 15f
            maxLines = 1
            inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        content.addView(passwordInput)

        addSpace(content, 16)

        label(content, "Confirm password", 13f, darkText, true)

        val confirmPasswordInput = EditText(this).apply {
            hint = "Re-enter your password"
            textSize = 15f
            maxLines = 1
            inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        content.addView(confirmPasswordInput)

        addSpace(content, 28)

        addButton(content, "Create Account") {

            val fullName = nameInput.text.toString().trim()
            val email = emailInput.text.toString().trim()
            val password = passwordInput.text.toString()
            val confirmPassword = confirmPasswordInput.text.toString()

            when {
                fullName.isEmpty() -> {
                    nameInput.error = "Enter your name"
                }

                !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches() -> {
                    emailInput.error = "Enter a valid email"
                }

                password.length < 6 -> {
                    passwordInput.error = "Password must be at least 6 characters"
                }

                password != confirmPassword -> {
                    confirmPasswordInput.error = "Passwords do not match"
                }

                else -> {
                    FirebaseAuth.getInstance()
                        .createUserWithEmailAndPassword(email, password)
                        .addOnCompleteListener { task ->

                            if (!task.isSuccessful) {
                                Toast.makeText(
                                    this,
                                    "Registration failed: ${task.exception?.localizedMessage}",
                                    Toast.LENGTH_LONG
                                ).show()
                                return@addOnCompleteListener
                            }

                            val user = task.result?.user

                            if (user == null) {
                                Toast.makeText(
                                    this,
                                    "Account created, but user details could not be loaded.",
                                    Toast.LENGTH_LONG
                                ).show()
                                return@addOnCompleteListener
                            }

                            val profile = hashMapOf<String, Any>(
                                "fullName" to fullName,
                                "email" to email,

                                "fitnessGoal" to selectedGoal,
                                "fitnessLevel" to selectedLevel,
                                "workoutDuration" to selectedDuration,
                                "preferredActivities" to selectedActivities.toList(),

                                "lastPeriodDate" to selectedLastPeriodDate,
                                "cycleIsIrregular" to cycleIsIrregular,
                                "cycleLength" to cycleLength,
                                "periodDuration" to periodDuration,
                                "periodEnergy" to selectedEnergy,
                                "periodSymptoms" to selectedSymptoms.toList(),

                                "fitnessSetupComplete" to true,
                                "cycleSetupComplete" to cycleSetupComplete,
                                "onboardingComplete" to true,

                                "createdAt" to FieldValue.serverTimestamp()
                            )

                            user.updateProfile(
                                userProfileChangeRequest {
                                    displayName = fullName
                                }
                            ).addOnCompleteListener {

                                db.collection("users")
                                    .document(user.uid)
                                    .set(profile)
                                    .addOnSuccessListener {

                                        FirebaseAuth.getInstance().signOut()

                                        isInitialOnboarding = false

                                        Toast.makeText(
                                            this,
                                            "Account created! Please log in to continue.",
                                            Toast.LENGTH_LONG
                                        ).show()

                                        showLogin()
                                    }
                                    .addOnFailureListener { error ->

                                        Toast.makeText(
                                            this,
                                            "Account created, but setup could not be saved: ${error.localizedMessage}",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                            }
                        }
                }
            }
        }

        addSpace(content, 14)

        addButton(content, "Back to Login", false) {
            showLogin()
        }

        scroll.addView(content)
        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
        )

        setContentView(root)
    }

    private fun showAccountProfile() {
        val root = startPage()

        // Main scrollable content
        val content = vertical().apply {
            setPadding(dp(20), dp(44), dp(20), dp(20))
        }

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            addView(content)
        }

        // Page heading
        label(content, "YOUR ACCOUNT", 12f, muted, true)
        addSpace(content, 8)

        label(content, "My Profile", 30f, plum, true)
        addSpace(content, 6)

        label(
            content,
            "Your space, your progress, your preferences.",
            14f,
            muted
        )

        addSpace(content, 24)

        // Account information
        val user = FirebaseAuth.getInstance().currentUser

        val accountCard = vertical().apply {
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = background(white, 18, lavender)
        }

        label(accountCard, "PERSONAL INFORMATION", 11f, muted, true)
        addSpace(accountCard, 14)

        label(
            accountCard,
            user?.displayName ?: "HerMove Member",
            21f,
            plum,
            true
        )

        addSpace(accountCard, 6)

        label(
            accountCard,
            user?.email ?: "No email available",
            14f,
            muted
        )

        content.addView(accountCard)

        addSpace(content, 26)

        // Preferences heading
        label(content, "YOUR PREFERENCES", 17f, darkText, true)
        addSpace(content, 12)

        // Fitness profile card
        val fitnessCard = vertical().apply {
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = background(white, 16, lavender)
        }

        label(fitnessCard, "Fitness profile", 16f, plum, true)
        addSpace(fitnessCard, 5)

        label(
            fitnessCard,
            "Goals, experience level and preferred activities",
            13f,
            muted
        )

        addSpace(fitnessCard, 12)

        addButton(fitnessCard, "Edit fitness profile  →", false) {
            showEditFitnessProfile()
        }

        content.addView(fitnessCard)

        addSpace(content, 14)

        // Cycle information card
        val cycleCard = vertical().apply {
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = background(white, 16, lavender)
        }

        label(cycleCard, "Cycle information", 16f, plum, true)
        addSpace(cycleCard, 5)

        label(
            cycleCard,
            "Cycle length, period details and symptoms",
            13f,
            muted
        )

        addSpace(cycleCard, 12)

        addButton(cycleCard, "Edit cycle information  →", false) {
            showCycleSetup()
        }

        content.addView(cycleCard)

        addSpace(content, 14)

        // Reminders card
        val reminderCard = vertical().apply {
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = background(white, 16, lavender)
        }

        label(reminderCard, "Daily reminders", 16f, plum, true)
        addSpace(reminderCard, 5)

        label(
            reminderCard,
            "Manage your workout and wellness reminders.",
            13f,
            muted
        )

        content.addView(reminderCard)

        addSpace(content, 14)

        // About HerMove card
        val aboutCard = vertical().apply {
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = background(white, 16, lavender)
        }

        label(aboutCard, "About HerMove", 16f, plum, true)
        addSpace(aboutCard, 5)

        label(
            aboutCard,
            "A fitness and wellness companion designed around you.",
            13f,
            muted
        )

        content.addView(aboutCard)

        addSpace(content, 26)

        // Log out
        addButton(content, "Log Out", false) {
            FirebaseAuth.getInstance().signOut()
            showWelcome()
        }

        addSpace(content, 14)

        label(
            content,
            "Your journey, your pace. ♡",
            13f,
            muted
        )

        addSpace(content, 12)

        // Add scrollable content to the screen
        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        // Bottom navigation — Profile selected
        addBottomNavigation(root, 4)

        setContentView(root)
    }


    private fun showEditFitnessProfile() {

        val user = FirebaseAuth.getInstance().currentUser

        if (user == null) {
            showWelcome()
            return
        }

        val userRef = db.collection("users").document(user.uid)

        userRef.get().addOnSuccessListener { document ->

            // Load saved preferences
            selectedGoal = document.getString("fitnessGoal") ?: selectedGoal
            selectedLevel = document.getString("fitnessLevel") ?: selectedLevel
            selectedDuration = document.getString("workoutDuration") ?: selectedDuration

            val savedActivities =
                document.get("preferredActivities") as? List<*>

            if (savedActivities != null) {
                selectedActivities.clear()
                selectedActivities.addAll(
                    savedActivities.filterIsInstance<String>()
                )
            }

            // Build editing screen
            val root = startPage()

            val scroll = ScrollView(this).apply {
                isFillViewport = true
            }

            val content = vertical().apply {
                setPadding(dp(22), dp(28), dp(22), dp(28))
            }

            label(content, "YOUR PREFERENCES", 12f, muted, true)
            addSpace(content, 10)

            label(content, "Edit fitness profile", 28f, plum, true)
            addSpace(content, 8)

            label(
                content,
                "Update your preferences whenever they change.",
                14f,
                muted
            )

            addSpace(content, 28)

            // Fitness goal
            label(content, "What's your main goal?", 17f, darkText, true)
            addSpace(content, 12)

            optionRow(
                content,
                listOf("Strength", "Endurance", "General fitness"),
                selectedGoal
            ) {
                selectedGoal = it
                showEditFitnessProfile()
            }

            addSpace(content, 24)

            // Experience level
            label(content, "Your experience level", 17f, darkText, true)
            addSpace(content, 12)

            optionRow(
                content,
                listOf("Beginner", "Intermediate", "Advanced"),
                selectedLevel
            ) {
                selectedLevel = it
                showEditFitnessProfile()
            }

            addSpace(content, 24)

            // Workout duration
            label(content, "Workout duration", 17f, darkText, true)
            addSpace(content, 12)

            optionRow(
                content,
                listOf("15 minutes", "30 minutes", "45 minutes"),
                selectedDuration
            ) {
                selectedDuration = it
                showEditFitnessProfile()
            }

            addSpace(content, 24)

            // Preferred activities
            label(content, "Preferred activities", 17f, darkText, true)
            addSpace(content, 6)

            label(content, "Select all that you enjoy.", 13f, muted)
            addSpace(content, 14)

            val activities = listOf(
                listOf("Strength", "Pilates"),
                listOf("HIIT", "Yoga"),
                listOf("Cardio", "Stretching")
            )

            activities.forEach { activityRow ->

                val row = horizontal()

                activityRow.forEachIndexed { index, activity ->

                    val activityChip = chip(
                        activity,
                        selectedActivities.contains(activity)
                    ) {
                        if (selectedActivities.contains(activity)) {
                            selectedActivities.remove(activity)
                        } else {
                            selectedActivities.add(activity)
                        }

                        showEditFitnessProfile()
                    }

                    val params = LinearLayout.LayoutParams(
                        0,
                        dp(48),
                        1f
                    )

                    if (index == 0) {
                        params.marginEnd = dp(8)
                    }

                    row.addView(activityChip, params)
                }

                content.addView(row)
                addSpace(content, 8)
            }

            addSpace(content, 24)

            // Save changes
            addButton(content, "Save Changes") {

                if (selectedActivities.isEmpty()) {
                    Toast.makeText(
                        this@MainActivity,
                        "Please select at least one activity.",
                        Toast.LENGTH_SHORT
                    ).show()

                } else {

                    val fitnessData = hashMapOf<String, Any>(
                        "fitnessGoal" to selectedGoal,
                        "fitnessLevel" to selectedLevel,
                        "workoutDuration" to selectedDuration,
                        "preferredActivities" to selectedActivities.toList()
                    )

                    userRef.update(fitnessData)
                        .addOnSuccessListener {

                            Toast.makeText(
                                this@MainActivity,
                                "Fitness profile updated!",
                                Toast.LENGTH_SHORT
                            ).show()

                            showAccountProfile()
                        }
                        .addOnFailureListener { error ->

                            Toast.makeText(
                                this@MainActivity,
                                "Could not save: ${error.localizedMessage}",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                }
            }

            addSpace(content, 12)

            addButton(content, "Cancel", false) {
                showAccountProfile()
            }

            scroll.addView(content)

            root.addView(
                scroll,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.MATCH_PARENT
                )
            )

            setContentView(root)

        }.addOnFailureListener { error ->

            Toast.makeText(
                this,
                "Could not load fitness profile: ${error.localizedMessage}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

}