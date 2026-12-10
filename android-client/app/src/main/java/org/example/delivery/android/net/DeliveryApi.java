package org.example.delivery.android.net;

import org.example.delivery.android.model.ApiModels;

import java.util.List;

import okhttp3.MultipartBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Headers;
import retrofit2.http.Multipart;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Part;
import retrofit2.http.Path;
import retrofit2.http.Query;

/**
 * Retrofit-контракт REST API службы доставки (backend КР №3).
 *
 * <p>Все методы собраны в одном интерфейсе, чтобы контракт было удобно сверять со
 * Swagger/OpenAPI ({@code /swagger-ui.html}). Базовый адрес заканчивается на {@code /api/}.</p>
 */
public interface DeliveryApi {
    // ---------------------------------------------------------------- auth
    @POST("auth/login")
    Call<ApiModels.AuthResponse> login(@Body ApiModels.LoginRequest request);

    @POST("auth/refresh")
    Call<ApiModels.AuthResponse> refresh(@Body ApiModels.RefreshRequest request);

    @POST("auth/logout")
    Call<Void> logout(@Body ApiModels.RefreshRequest request);

    @POST("auth/change-password")
    Call<Void> changePassword(@Body ApiModels.ChangePasswordRequest request);

    @POST("auth/change-initial-password")
    Call<Void> changeInitialPassword(@Body ApiModels.InitialPasswordChangeRequest request);

    @GET("auth/me")
    Call<ApiModels.CurrentUser> me();

    // ---------------------------------------------------------------- analytics
    @GET("analytics/summary")
    Call<ApiModels.Analytics> analytics();

    // ---------------------------------------------------------------- orders
    @GET("orders")
    Call<ApiModels.PageResponse<ApiModels.Order>> orders(
            @Query("q") String query,
            @Query("page") int page,
            @Query("size") int size,
            @Query("sort") String sort
    );

    @GET("orders/{id}")
    Call<ApiModels.Order> order(@Path("id") String id);

    @POST("orders")
    Call<ApiModels.Order> createOrder(@Body ApiModels.OrderRequest request);

    @PUT("orders/{id}")
    Call<ApiModels.Order> updateOrder(@Path("id") String id, @Body ApiModels.OrderRequest request);

    /** Архивирование (мягкое удаление). */
    @DELETE("orders/{id}")
    Call<ApiModels.Order> archiveOrder(@Path("id") String id);

    @POST("orders/{id}/restore")
    Call<ApiModels.Order> restoreOrder(@Path("id") String id);

    /** Окончательное удаление: только ADMIN и только архивный заказ. */
    @Headers("X-Confirm-Delete: PERMANENTLY_DELETE")
    @DELETE("orders/{id}/permanent")
    Call<Void> permanentDeleteOrder(@Path("id") String id);

    @POST("orders/bulk")
    Call<ApiModels.BulkResult> bulk(@Body ApiModels.BulkRequest request);

    @GET("orders/export")
    Call<ResponseBody> exportOrders(@Query("q") String query);

    @Multipart
    @POST("orders/import/preview")
    Call<ApiModels.ImportPreview> previewImport(@Query("mode") ApiModels.ImportMode mode,
                                                @Part MultipartBody.Part file);

    @Multipart
    @POST("orders/import/apply")
    Call<ApiModels.ImportResult> applyImport(@Query("mode") ApiModels.ImportMode mode,
                                             @Part MultipartBody.Part file);

    // ---------------------------------------------------------------- notes
    @GET("orders/{orderId}/notes")
    Call<List<ApiModels.Note>> notes(@Path("orderId") String orderId);

    @POST("orders/{orderId}/notes")
    Call<ApiModels.Note> createNote(@Path("orderId") String orderId, @Body ApiModels.NoteRequest request);

    @PUT("orders/{orderId}/notes/{noteId}")
    Call<ApiModels.Note> updateNote(@Path("orderId") String orderId,
                                    @Path("noteId") String noteId,
                                    @Body ApiModels.NoteRequest request);

    @DELETE("orders/{orderId}/notes/{noteId}")
    Call<Void> deleteNote(@Path("orderId") String orderId, @Path("noteId") String noteId);

    // ---------------------------------------------------------------- clients (справочник)
    @GET("clients")
    Call<List<ApiModels.Client>> clients(@Query("activeOnly") boolean activeOnly);

    @POST("clients")
    Call<ApiModels.Client> createClient(@Body ApiModels.ClientRequest request);

    @PUT("clients/{id}")
    Call<ApiModels.Client> updateClient(@Path("id") String id, @Body ApiModels.ClientRequest request);

    @PATCH("clients/{id}/active")
    Call<ApiModels.Client> setClientActive(@Path("id") String id,
                                           @Query("active") boolean active,
                                           @Query("version") long version);

    // ---------------------------------------------------------------- admin
    @GET("admin/users")
    Call<ApiModels.PageResponse<ApiModels.User>> users(@Query("page") int page,
                                                       @Query("size") int size,
                                                       @Query("sort") String sort);

    @POST("admin/users")
    Call<ApiModels.User> createUser(@Body ApiModels.CreateUserRequest request);

    @PUT("admin/users/{id}")
    Call<ApiModels.User> updateUser(@Path("id") String id, @Body ApiModels.UpdateUserRequest request);

    @POST("admin/users/{id}/reset-password")
    Call<Void> resetUserPassword(@Path("id") String id, @Body ApiModels.ResetPasswordRequest request);

    @GET("admin/audit")
    Call<ApiModels.PageResponse<ApiModels.Audit>> audit(@Query("q") String query,
                                                        @Query("page") int page,
                                                        @Query("size") int size,
                                                        @Query("sort") String sort);
}
