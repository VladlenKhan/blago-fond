package ru.mirea.fund.android.net;

import okhttp3.MultipartBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.*;
import ru.mirea.fund.android.model.FundModels.*;

import java.util.List;
import java.util.Map;

public interface FundApi {
    @POST("auth/login") Call<Tokens> login(@Body Login body);
    @POST("auth/refresh") Call<Tokens> refresh(@Body Map<String, String> body);
    @POST("auth/logout") Call<Void> logout(@Header("Authorization") String authorization, @Body Map<String, String> body);
    @POST("auth/password") Call<Tokens> password(@Body Map<String, String> body);
    @GET("auth/me") Call<User> currentUser();

    @GET("analytics/summary") Call<Summary> summary();
    @GET("donations") Call<Page<Donation>> donations(@QueryMap Map<String, String> filters);
    @GET("donations/{id}") Call<Donation> donation(@Path("id") String id);
    @POST("donations") Call<Donation> createDonation(@Body Map<String, Object> body);
    @PUT("donations/{id}") Call<Donation> editDonation(@Path("id") String id, @Body Map<String, Object> body);
    @DELETE("donations/{id}") Call<Donation> archive(@Path("id") String id);
    @POST("donations/{id}/restore") Call<Donation> restore(@Path("id") String id);
    @DELETE("donations/{id}/permanent") Call<Void> deleteDonation(@Path("id") String id);
    @POST("donations/bulk") Call<BulkResult> bulk(@Body Map<String, Object> body);

    @GET("donations/{id}/notes") Call<List<Note>> notes(@Path("id") String id);
    @POST("donations/{id}/notes") Call<Note> createNote(@Path("id") String id, @Body Map<String, Object> body);
    @PUT("donations/{id}/notes/{note}") Call<Note> editNote(@Path("id") String id, @Path("note") String note,
                                                           @Body Map<String, Object> body);
    @DELETE("donations/{id}/notes/{note}") Call<Void> deleteNote(@Path("id") String id, @Path("note") String note);

    @Multipart @POST("donations/import/preview")
    Call<CsvPreview> preview(@Query("mode") String mode, @Part MultipartBody.Part file);
    @POST("donations/import/apply")
    Call<CsvApplied> apply(@Body Map<String, String> body);
    @Streaming @GET("donations/export")
    Call<ResponseBody> export(@QueryMap Map<String, String> filters);

    @GET("donors") Call<List<Donor>> donors();
    @POST("donors") Call<Donor> createDonor(@Body Map<String, Object> body);
    @PUT("donors/{id}") Call<Donor> editDonor(@Path("id") int id, @Body Map<String, Object> body);

    @GET("admin/users") Call<Page<User>> users(@Query("page") int page, @Query("size") int size);
    @POST("admin/users") Call<ProvisionedUser> createUser(@Body Map<String, Object> body);
    @PUT("admin/users/{id}") Call<User> editUser(@Path("id") String id, @Body Map<String, Object> body);
    @POST("admin/users/{id}/reset-password") Call<ProvisionedUser> resetUser(@Path("id") String id);
    @GET("admin/audit") Call<Page<Audit>> audit(@Query("page") int page, @Query("size") int size,
                                               @Query("q") String query, @Query("sort") String sort);
}
