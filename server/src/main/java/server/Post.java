package server;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Post {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, unique = true)
    private String slug;

    private String description;

    @JdbcTypeCode(SqlTypes.ARRAY)
    private List<String> tags = new ArrayList<>();

    @Column(columnDefinition = "text", nullable = false)
    private String content;

    @Column(nullable = false)
    private boolean isPublished;

    private Instant publishedAt;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant updatedAt;

    private Instant deletedAt;

    private String thumbnailUrl;

    @Builder
    private Post(String title, String slug, String description, List<String> tags,
                 String content, String thumbnailUrl) {
        this.title = title;
        this.slug = slug;
        this.description = description;
        this.tags = tags != null ? new ArrayList<>(tags) : new ArrayList<>();
        this.content = content;
        this.thumbnailUrl = thumbnailUrl;
    }

    /** 발행. publishedAt이 비어 있는 발행 글이 생기지 않도록 공개 상태는 여기서만 바꾼다 */
    public void publish(Instant publishedAt) {
        this.isPublished = true;
        this.publishedAt = Objects.requireNonNull(publishedAt, "publishedAt");
    }

    public void softDelete() {
        this.deletedAt = Instant.now();
    }

    public void update(String title, String description, List<String> tags, String content, String thumbnailUrl) {
        this.title = title;
        this.description = description;
        this.tags = new ArrayList<>(tags);
        this.content = content;
        this.thumbnailUrl = thumbnailUrl;
    }

    /** 비공개로 내린다. publishedAt은 남겨서 다시 발행하면 원래 발행일로 돌아간다 */
    public void unpublish() {
        this.isPublished = false;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
