package com.example.tutorial

import androidx.lifecycle.ViewModel
import com.example.settings.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class TutorialStepType {
    DRAG,
    AIM,
    RELEASE,
    WIN
}

data class TutorialPage(
    val stepNumber: Int,
    val type: TutorialStepType,
    val titleEn: String,
    val titleBn: String,
    val subtitleEn: String,
    val subtitleBn: String,
    val bodyEn: String,
    val bodyBn: String
)

object TutorialCatalog {
    val pages: List<TutorialPage> = listOf(
        TutorialPage(
            stepNumber = 1,
            type = TutorialStepType.DRAG,
            titleEn = "DRAG",
            titleBn = "টেনে ধরুন",
            subtitleEn = "Touch & Pull Backward",
            subtitleBn = "কলম স্পর্শ করে পিছনে টানুন",
            bodyEn = "Touch your pen on the wooden desk and drag your finger backward like a slingshot to prepare your flick.",
            bodyBn = "কাঠের ডেস্কের ওপর আপনার কলমটি স্পর্শ করুন এবং গুলতির মতো আঙুল পিছনে টেনে শট প্রস্তুত করুন।"
        ),
        TutorialPage(
            stepNumber = 2,
            type = TutorialStepType.AIM,
            titleEn = "AIM",
            titleBn = "নিশানা নিন",
            subtitleEn = "Line, Arrow & Power Meter",
            subtitleBn = "নিশানা রেখা, তীর ও শক্তির মিটার",
            bodyEn = "Watch the dashed aiming line and direction arrow to target your opponent's pen. Pull farther back to charge higher flick power.",
            bodyBn = "প্রতিপক্ষের কলমে আঘাত করতে ড্যাশড নিশানা রেখা ও তীরচিহ্ন দেখে লক্ষ্য ঠিক করুন। বেশি শক্তির জন্য আরেকটু পিছনে টানুন।"
        ),
        TutorialPage(
            stepNumber = 3,
            type = TutorialStepType.RELEASE,
            titleEn = "RELEASE",
            titleBn = "ছেড়ে দিন",
            subtitleEn = "Launch Your Pen",
            subtitleBn = "কলমটি ফ্লিক করুন",
            bodyEn = "Lift your finger to launch your pen across the desk! If you change your mind, slide back close to the pen to cancel safely.",
            bodyBn = "আঙুল ছেড়ে দিলেই কলমটি ডেস্কে ছুটে যাবে! শট বাতিল করতে চাইলে আঙুল আবার কলমের কাছে ফিরিয়ে আনুন।"
        ),
        TutorialPage(
            stepNumber = 4,
            type = TutorialStepType.WIN,
            titleEn = "WIN",
            titleBn = "জয়লাভ করুন",
            subtitleEn = "Knock Opponent Off the Desk",
            subtitleBn = "প্রতিপক্ষকে ডেস্ক থেকে ফেলে দিন",
            bodyEn = "Push the opponent's pen past the wooden desk edge while keeping your own pen safely on the table. Win 2 rounds to claim the match!",
            bodyBn = "নিজের কলম টেবিলে নিরাপদ রেখে প্রতিপক্ষের কলমটি ডেস্কের কিনারা থেকে ফেলে দিন। ২ রাউন্ড জিতলেই আপনি ম্যাচ বিজয়ী!"
        )
    )
}

data class TutorialUiState(
    val currentIndex: Int = 0,
    val pages: List<TutorialPage> = TutorialCatalog.pages,
    val isCompleted: Boolean = false
) {
    val totalSteps: Int
        get() = pages.size

    val isFirstStep: Boolean
        get() = currentIndex <= 0

    val isLastStep: Boolean
        get() = currentIndex >= pages.lastIndex

    val currentPage: TutorialPage
        get() = pages[currentIndex.coerceIn(0, pages.lastIndex)]
}

/**
 * Pure, testable tutorial navigation state controller backed by the single SettingsRepository.
 */
class TutorialViewModel(
    private val settingsRepository: SettingsRepository = SettingsRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        TutorialUiState(
            currentIndex = 0,
            pages = TutorialCatalog.pages,
            isCompleted = settingsRepository.getSettings().tutorialCompleted
        )
    )
    val uiState: StateFlow<TutorialUiState> = _uiState.asStateFlow()

    fun syncCompletion(completed: Boolean) {
        _uiState.update { it.copy(isCompleted = completed) }
    }

    fun resetToFirstStep() {
        _uiState.update { it.copy(currentIndex = 0) }
    }

    fun nextStep(): Boolean {
        val current = _uiState.value
        if (current.isLastStep) return false
        _uiState.update { it.copy(currentIndex = (it.currentIndex + 1).coerceAtMost(it.pages.lastIndex)) }
        return true
    }

    fun previousStep(): Boolean {
        val current = _uiState.value
        if (current.isFirstStep) return false
        _uiState.update { it.copy(currentIndex = (it.currentIndex - 1).coerceAtLeast(0)) }
        return true
    }

    fun goToStep(index: Int) {
        _uiState.update { it.copy(currentIndex = index.coerceIn(0, it.pages.lastIndex)) }
    }

    fun skipTutorial() {
        settingsRepository.setTutorialCompleted(true)
        _uiState.update { it.copy(isCompleted = true) }
    }

    fun finishTutorial() {
        settingsRepository.setTutorialCompleted(true)
        _uiState.update { it.copy(isCompleted = true) }
    }

    fun shouldAutoShowOnLaunch(): Boolean = !settingsRepository.getSettings().tutorialCompleted
}
