package com.example.github

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming
import retrofit2.http.Url

@JsonClass(generateAdapter = true)
data class GitHubRepoPermissionsDto(
    val admin: Boolean = false,
    val maintain: Boolean = false,
    val push: Boolean = false,
    val triage: Boolean = false,
    val pull: Boolean = false
)

@JsonClass(generateAdapter = true)
data class GitHubRepoDto(
    @Json(name = "full_name") val fullName: String = "",
    @Json(name = "default_branch") val defaultBranch: String = "main",
    val private: Boolean = false,
    @Json(name = "open_issues_count") val openIssuesCount: Int = 0,
    @Json(name = "html_url") val htmlUrl: String = "",
    val permissions: GitHubRepoPermissionsDto? = null
)

@JsonClass(generateAdapter = true)
data class GitHubContentDto(
    val name: String = "",
    val path: String = "",
    val sha: String = "",
    val size: Long = 0L,
    val encoding: String? = null,
    val content: String? = null,
    @Json(name = "html_url") val htmlUrl: String = ""
)

@JsonClass(generateAdapter = true)
data class GitHubGitObjectDto(
    val sha: String = "",
    val type: String = ""
)

@JsonClass(generateAdapter = true)
data class GitHubGitRefDto(
    val ref: String = "",
    @Json(name = "object") val gitObject: GitHubGitObjectDto = GitHubGitObjectDto()
)

@JsonClass(generateAdapter = true)
data class CreateGitRefRequestDto(
    val ref: String,
    val sha: String
)

@JsonClass(generateAdapter = true)
data class CommitFileRequestDto(
    val message: String,
    val content: String, // Base64 encoded
    val branch: String,
    val sha: String? = null
)

@JsonClass(generateAdapter = true)
data class CommitResultContentDto(
    val path: String = "",
    val sha: String = ""
)

@JsonClass(generateAdapter = true)
data class CommitResultCommitDto(
    val sha: String = "",
    @Json(name = "html_url") val htmlUrl: String = ""
)

@JsonClass(generateAdapter = true)
data class CommitFileResponseDto(
    val content: CommitResultContentDto? = null,
    val commit: CommitResultCommitDto? = null
)

@JsonClass(generateAdapter = true)
data class GitHubBranchRefInfoDto(
    val ref: String = "",
    val sha: String = ""
)

@JsonClass(generateAdapter = true)
data class GitHubPullRequestDto(
    val id: Long = 0L,
    val number: Int = 0,
    val title: String = "",
    val state: String = "",
    val body: String? = null,
    @Json(name = "html_url") val htmlUrl: String = "",
    val head: GitHubBranchRefInfoDto = GitHubBranchRefInfoDto(),
    val base: GitHubBranchRefInfoDto = GitHubBranchRefInfoDto(),
    val mergeable: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class CreatePullRequestBodyDto(
    val title: String,
    val head: String,
    val base: String,
    val body: String = ""
)

@JsonClass(generateAdapter = true)
data class MergePullRequestBodyDto(
    @Json(name = "commit_title") val commitTitle: String,
    @Json(name = "merge_method") val mergeMethod: String = "squash"
)

@JsonClass(generateAdapter = true)
data class MergePullRequestResponseDto(
    val sha: String = "",
    val merged: Boolean = false,
    val message: String = ""
)

@JsonClass(generateAdapter = true)
data class WorkflowDispatchBodyDto(
    val ref: String,
    val inputs: Map<String, String>? = null
)

@JsonClass(generateAdapter = true)
data class WorkflowRunItemDto(
    val id: Long = 0L,
    val name: String = "Android CI",
    @Json(name = "head_branch") val headBranch: String = "main",
    @Json(name = "head_sha") val headSha: String = "",
    val status: String = "unknown",
    val conclusion: String? = null,
    @Json(name = "html_url") val htmlUrl: String = "",
    @Json(name = "artifacts_url") val artifactsUrl: String = "",
    @Json(name = "created_at") val createdAt: String = ""
)

@JsonClass(generateAdapter = true)
data class WorkflowRunsResponseDto(
    @Json(name = "workflow_runs") val workflowRuns: List<WorkflowRunItemDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class WorkflowStepDto(
    val name: String = "",
    val status: String = "",
    val conclusion: String? = null,
    val number: Int = 0
)

@JsonClass(generateAdapter = true)
data class WorkflowJobDto(
    val id: Long = 0L,
    val name: String = "",
    val status: String = "",
    val conclusion: String? = null,
    @Json(name = "html_url") val htmlUrl: String = "",
    val steps: List<WorkflowStepDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class WorkflowJobsResponseDto(
    val jobs: List<WorkflowJobDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class CheckRunAnnotationDto(
    val path: String = "",
    @Json(name = "start_line") val startLine: Int = 0,
    @Json(name = "end_line") val endLine: Int = 0,
    @Json(name = "annotation_level") val annotationLevel: String = "",
    val message: String = "",
    val title: String? = null
)

@JsonClass(generateAdapter = true)
data class WorkflowArtifactDto(
    val id: Long = 0L,
    val name: String = "",
    @Json(name = "archive_download_url") val archiveDownloadUrl: String = "",
    @Json(name = "size_in_bytes") val sizeInBytes: Long = 0L,
    val expired: Boolean = false
)

@JsonClass(generateAdapter = true)
data class WorkflowArtifactsResponseDto(
    val artifacts: List<WorkflowArtifactDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GitHubReleaseAssetDto(
    val name: String = "",
    @Json(name = "browser_download_url") val browserDownloadUrl: String = ""
)

@JsonClass(generateAdapter = true)
data class GitHubReleaseDto(
    @Json(name = "tag_name") val tagName: String = "",
    val name: String = "",
    @Json(name = "html_url") val htmlUrl: String = "",
    val body: String? = null,
    @Json(name = "published_at") val publishedAt: String = "",
    val assets: List<GitHubReleaseAssetDto> = emptyList()
)

interface GitHubRestApi {

    @GET("repos/{owner}/{repo}")
    suspend fun getRepo(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): Response<GitHubRepoDto>

    @GET("repos/{owner}/{repo}/contents/{path}")
    suspend fun getRepoContent(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("path", encoded = true) path: String,
        @Query("ref") ref: String? = null
    ): Response<GitHubContentDto>

    @GET("repos/{owner}/{repo}/git/ref/{ref}")
    suspend fun getGitRef(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("ref", encoded = true) ref: String
    ): Response<GitHubGitRefDto>

    @POST("repos/{owner}/{repo}/git/refs")
    suspend fun createGitRef(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: CreateGitRefRequestDto
    ): Response<GitHubGitRefDto>

    @PUT("repos/{owner}/{repo}/contents/{path}")
    suspend fun commitRepoFile(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("path", encoded = true) path: String,
        @Body body: CommitFileRequestDto
    ): Response<CommitFileResponseDto>

    @POST("repos/{owner}/{repo}/pulls")
    suspend fun createPullRequest(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: CreatePullRequestBodyDto
    ): Response<GitHubPullRequestDto>

    @GET("repos/{owner}/{repo}/pulls")
    suspend fun listPullRequests(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("state") state: String = "open",
        @Query("per_page") perPage: Int = 20
    ): Response<List<GitHubPullRequestDto>>

    @PUT("repos/{owner}/{repo}/pulls/{pull_number}/merge")
    suspend fun mergePullRequest(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("pull_number") pullNumber: Int,
        @Body body: MergePullRequestBodyDto
    ): Response<MergePullRequestResponseDto>

    @POST("repos/{owner}/{repo}/actions/workflows/{workflow_id}/dispatches")
    suspend fun dispatchWorkflow(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("workflow_id") workflowId: String,
        @Body body: WorkflowDispatchBodyDto
    ): Response<Unit>

    @GET("repos/{owner}/{repo}/actions/runs")
    suspend fun listWorkflowRuns(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("per_page") perPage: Int = 10
    ): Response<WorkflowRunsResponseDto>

    @GET("repos/{owner}/{repo}/actions/runs/{run_id}/jobs")
    suspend fun listRunJobs(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("run_id") runId: Long
    ): Response<WorkflowJobsResponseDto>

    @GET("repos/{owner}/{repo}/check-runs/{check_run_id}/annotations")
    suspend fun listCheckRunAnnotations(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("check_run_id") checkRunId: Long
    ): Response<List<CheckRunAnnotationDto>>

    @Streaming
    @GET("repos/{owner}/{repo}/actions/runs/{run_id}/logs")
    suspend fun downloadRunLogs(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("run_id") runId: Long
    ): Response<ResponseBody>

    @GET("repos/{owner}/{repo}/actions/runs/{run_id}/artifacts")
    suspend fun listRunArtifacts(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("run_id") runId: Long
    ): Response<WorkflowArtifactsResponseDto>

    @Streaming
    @GET
    suspend fun downloadBinaryUrl(@Url url: String): Response<ResponseBody>

    @GET("repos/{owner}/{repo}/releases/latest")
    suspend fun getLatestRelease(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): Response<GitHubReleaseDto>
}
