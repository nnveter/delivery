package org.example.delivery.android.model;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Транспортные DTO Android-клиента службы доставки.
 *
 * <p>Поля совпадают с record-классами backend КР №3 ({@code org.example.delivery.dto}).
 * Даты приходят как ISO-строки (Instant), UUID — как строки.</p>
 */
public final class ApiModels {
    private ApiModels() {
    }

    /** Серверные коды ролей остаются английскими; UI локализует их отдельно. */
    public enum Role { VIEWER, DISPATCHER, ADMIN }

    /** Статусы заказа из КР №1 (порядок совпадает с жизненным циклом). */
    public enum DeliveryStatus {
        CREATED,
        CONFIRMED,
        ASSIGNED_TO_COURIER,
        PICKED_UP,
        IN_TRANSIT,
        DELIVERED,
        CANCELLED
    }

    /** Вычисляемый на сервере приоритет. NOT_APPLICABLE — для доставленных и отменённых. */
    public enum PriorityLevel {
        NOT_APPLICABLE,
        LOW,
        NORMAL,
        HIGH,
        URGENT
    }

    public enum BulkAction { ARCHIVE, RESTORE, SET_STATUS, ADD_TAG, REMOVE_TAG }

    public enum ImportMode { CREATE_ONLY, UPSERT_BY_ORDER_NUMBER }

    // ---------------------------------------------------------------- auth

    /** Тип NATIVE нужен, чтобы backend вернул refresh-токен в JSON, а не в cookie. */
    public static final class LoginRequest {
        public String email;
        public String password;
        public String clientType = "NATIVE";

        public LoginRequest(String email, String password) {
            this.email = email;
            this.password = password;
        }
    }

    public static final class RefreshRequest {
        public String refreshToken;

        public RefreshRequest(String refreshToken) {
            this.refreshToken = refreshToken;
        }
    }

    public static final class ChangePasswordRequest {
        public String currentPassword;
        public String newPassword;

        public ChangePasswordRequest(String currentPassword, String newPassword) {
            this.currentPassword = currentPassword;
            this.newPassword = newPassword;
        }
    }

    /** Первичная смена временного пароля: старый пароль уже проверен при входе. */
    public static final class InitialPasswordChangeRequest {
        public String newPassword;

        public InitialPasswordChangeRequest(String newPassword) {
            this.newPassword = newPassword;
        }
    }

    public static final class CurrentUser {
        public String id;
        public String email;
        public String displayName;
        public Set<Role> roles;
        public boolean passwordChangeRequired;

        public boolean isAdmin() {
            return roles != null && roles.contains(Role.ADMIN);
        }

        /** Создавать и менять заказы могут диспетчер и администратор. */
        public boolean canEdit() {
            return isAdmin() || (roles != null && roles.contains(Role.DISPATCHER));
        }
    }

    public static final class AuthResponse {
        public String accessToken;
        public String accessExpiresAt;
        public String refreshToken;
        public String refreshExpiresAt;
        public CurrentUser user;
    }

    public static final class PageResponse<T> {
        public List<T> content;
        public int page;
        public int size;
        public long totalElements;
        public int totalPages;
        public boolean first;
        public boolean last;
    }

    // ---------------------------------------------------------------- orders

    /** Карточка заказа (OrderResponse). */
    public static final class Order {
        public String id;
        public String orderNumber;
        public String clientId;
        public String clientName;
        public String clientPhone;
        public String pickupAddress;
        public String deliveryAddress;
        public String description;
        public BigDecimal weight;
        public BigDecimal price;
        public boolean fragile;
        public DeliveryStatus status;
        public PriorityLevel priority;
        public boolean archived;
        public String archivedAt;
        public Set<String> tags;
        public String createdAt;
        public String updatedAt;
        public long version;
    }

    /** Создание/изменение заказа (OrderRequest). Приоритет клиент не передаёт. */
    public static final class OrderRequest {
        public String orderNumber;
        public String clientId;
        public String pickupAddress;
        public String deliveryAddress;
        public String description;
        public BigDecimal weight;
        public BigDecimal price;
        public boolean fragile;
        public DeliveryStatus status;
        public Set<String> tags;
        public Long version;
    }

    public static final class BulkRequest {
        public Set<String> ids;
        public BulkAction action;
        public DeliveryStatus status;
        public String tag;
    }

    public static final class BulkFailure {
        public String id;
        public String message;
    }

    public static final class BulkResult {
        public int requested;
        public int succeeded;
        public List<BulkFailure> failures;
    }

    // ---------------------------------------------------------------- clients (справочник)

    public static final class Client {
        public String id;
        public String fullName;
        public String phone;
        public String email;
        public String address;
        public boolean active;
        public String createdAt;
        public String updatedAt;
        public long version;

        @Override
        public String toString() {
            return fullName == null ? "" : fullName;
        }
    }

    public static final class ClientRequest {
        public String fullName;
        public String phone;
        public String email;
        public String address;
        public Boolean active;
        public Long version;
    }

    // ---------------------------------------------------------------- notes

    public static final class Note {
        public String id;
        public String orderId;
        public String authorId;
        public String authorName;
        public String body;
        public boolean pinned;
        public String createdAt;
        public String updatedAt;
        public long version;
    }

    public static final class NoteRequest {
        public String body;
        public boolean pinned;
        public Long version;

        public NoteRequest(String body, boolean pinned, Long version) {
            this.body = body;
            this.pinned = pinned;
            this.version = version;
        }
    }

    // ---------------------------------------------------------------- users

    public static final class User {
        public String id;
        public String email;
        public String displayName;
        public boolean enabled;
        public boolean passwordChangeRequired;
        public Set<Role> roles;
        public String lockedUntil;
        public String createdAt;
        public String updatedAt;
        public long version;
    }

    public static final class CreateUserRequest {
        public String email;
        public String displayName;
        public String temporaryPassword;
        public Set<Role> roles;
    }

    public static final class UpdateUserRequest {
        public String email;
        public String displayName;
        public boolean enabled;
        public Set<Role> roles;
        public long version;
    }

    public static final class ResetPasswordRequest {
        public String temporaryPassword;

        public ResetPasswordRequest(String temporaryPassword) {
            this.temporaryPassword = temporaryPassword;
        }
    }

    // ---------------------------------------------------------------- analytics / audit / csv

    public static final class NamedCount {
        public String name;
        public long count;
    }

    /** Аналитическая сводка (AnalyticsResponse). */
    public static final class Analytics {
        public long total;
        public long active;
        public long archived;
        public long fragile;
        public BigDecimal averagePrice;
        public BigDecimal averageWeight;
        public List<NamedCount> byClient;
        public List<NamedCount> byStatus;
        public List<NamedCount> byPriority;
    }

    public static final class Audit {
        public String id;
        public String actorId;
        public String actorEmail;
        public String eventType;
        public String entityType;
        public String entityId;
        public String summary;
        public String correlationId;
        public String ipAddress;
        public String occurredAt;
        public String detailsJson;
    }

    public static final class RowIssue {
        public long row;
        public String field;
        public String message;
    }

    public static final class ImportPreview {
        public int totalRows;
        public int validRows;
        public int invalidRows;
        public List<RowIssue> issues;
    }

    public static final class ImportResult {
        public int totalRows;
        public int created;
        public int updated;
        public int skipped;
        public List<RowIssue> issues;
    }

    public static final class ApiError {
        public String code;
        public String message;
        public String correlationId;
        public Map<String, String> validationErrors;
    }
}
