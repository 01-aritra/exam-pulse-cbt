package com.example.network

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

interface CbtApiService {
    @GET("api/health")
    suspend fun healthCheck(): HealthResponse

    @GET("api/sync/snapshot")
    suspend fun pullSnapshot(): SyncSnapshotDto

    @POST("api/sync/push")
    suspend fun pushSnapshot(@Body payload: SyncSnapshotDto): PushSyncResponse

    @POST("api/student/join")
    suspend fun studentJoin(@Body request: StudentJoinRequest): StudentJoinApiResponse

    @POST("api/student/sessions/{sessionId}/start")
    suspend fun startSession(@Path("sessionId") sessionId: Long): ExamSessionDto

    @PUT("api/student/sessions/{sessionId}/answer")
    suspend fun saveAnswer(
        @Path("sessionId") sessionId: Long,
        @Body request: SaveAnswerRequest
    ): ExamSessionDto

    @POST("api/student/sessions/{sessionId}/heartbeat")
    suspend fun sendHeartbeat(
        @Path("sessionId") sessionId: Long,
        @Body request: HeartbeatRequest
    ): ExamSessionDto

    @POST("api/student/sessions/{sessionId}/focus-alert")
    suspend fun reportFocusAlert(@Path("sessionId") sessionId: Long): ExamSessionDto

    @POST("api/student/sessions/{sessionId}/submit")
    suspend fun submitExam(
        @Path("sessionId") sessionId: Long,
        @Body request: SubmitExamRequest
    ): ExamSessionDto
}
