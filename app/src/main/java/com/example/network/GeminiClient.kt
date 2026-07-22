package com.example.network

import com.example.BuildConfig
import com.squareup.moshi.JsonClass
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class GeminiRequest(
    val contents: List<Content>
)

@JsonClass(generateAdapter = true)
data class Content(
    val parts: List<Part>
)

@JsonClass(generateAdapter = true)
data class Part(
    val text: String
)

@JsonClass(generateAdapter = true)
data class GeminiResponse(
    val candidates: List<Candidate>?
)

@JsonClass(generateAdapter = true)
data class Candidate(
    val content: Content?
)

interface GeminiApiService {
    @POST("v1beta/models/gemini-3.5-flash:generateContent")
    suspend fun generateContent(
        @Query("key") apiKey: String,
        @Body request: GeminiRequest
    ): GeminiResponse
}

object GeminiClient {
    private const val BASE_URL = "https://generativelanguage.googleapis.com/"

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create())
        .build()

    val service: GeminiApiService = retrofit.create(GeminiApiService::class.java)

    suspend fun fetchClinicalRecommendations(
        specialty: String,
        testName: String,
        patientName: String,
        patientAge: String,
        patientGender: String,
        results: String,
        risk: String
    ): String {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return "Erreur : Clé API non configurée. Urgèle peut configurer la clé dans le panneau des secrets pour activer les recommandations IA."
        }

        val systemInstruction = "Vous êtes un médecin conseil virtuel assistant Urgèle, une technicienne de laboratoire d'analyses biomédicales chevronnée. Votre rôle est de fournir des recommandations thérapeutiques personnalisées, de l'éducation patient, et une interprétation concise des résultats en français, de manière ultra-professionnelle et respectueuse de la confidentialité médicale."
        
        val promptText = """
            $systemInstruction
            
            DÉTAILS DU PATIENT:
            - Nom (masqué pour confidentialité): ${patientName.firstOrNull() ?: ""}***
            - Âge: $patientAge ans
            - Genre: $patientGender
            
            ANALYSE BIOMÉDICALE:
            - Spécialité: $specialty
            - Examen: $testName
            - Résultats: $results
            - Risque Clinique Déterminé: $risk
            
            Veuillez générer des recommandations thérapeutiques personnalisées, des précautions cliniques, et des pistes d'examens complémentaires. Répondez de manière structurée avec des puces claires en français. Ajoutez une mention légale discrète à la fin indiquant que ces informations sont générées par IA pour assister la décision clinique et doivent être validées médicalement.
        """.trimIndent()

        val request = GeminiRequest(
            contents = listOf(Content(parts = listOf(Part(text = promptText))))
        )

        return try {
            val response = service.generateContent(apiKey, request)
            response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                ?: "Aucune recommandation disponible pour cet examen."
        } catch (e: Exception) {
            "Impossible de générer des recommandations cliniques via IA : ${e.localizedMessage ?: "Erreur de connexion"}"
        }
    }
}
