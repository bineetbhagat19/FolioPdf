package com.example

import android.app.Application
import com.example.data.FolioDatabase
import com.example.data.PdfVaultRepository
import com.example.data.ThemePreferences
import com.example.monetization.BillingManager
import com.example.monetization.RewardedAdManager
import com.example.pdf.PdfEngine
import com.example.security.EncryptedVaultStorage
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class FolioApplication : Application() {

  lateinit var repository: PdfVaultRepository
    private set

  lateinit var themePreferences: ThemePreferences
    private set

  lateinit var pdfEngine: PdfEngine
    private set

  lateinit var rewardedAdManager: RewardedAdManager
    private set

  lateinit var billingManager: BillingManager
    private set

  override fun onCreate() {
    super.onCreate()
    PDFBoxResourceLoader.init(applicationContext)

    val database = FolioDatabase.getInstance(applicationContext)
    val vaultStorage = EncryptedVaultStorage(applicationContext)
    pdfEngine = PdfEngine(applicationContext)
    repository = PdfVaultRepository(
      dao = database.pdfDocumentDao(),
      storage = vaultStorage,
      pdfEngine = pdfEngine
    )
    themePreferences = ThemePreferences(applicationContext)
    rewardedAdManager = RewardedAdManager(applicationContext)
    billingManager = BillingManager(applicationContext, themePreferences)
  }
}
