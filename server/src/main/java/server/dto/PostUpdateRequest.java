package server.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * PUT /api/posts/{slug} 요청 바디. 전체 교체라서 null이나 빈 값은 "비운다"는 뜻이다.
 * slug는 경로로만 받고 바꾸지 않는다.
 */
public record PostUpdateRequest(
        @NotBlank @Size(max = 255) String title,
        String description,
        List<String> tags,
        @NotBlank String content,
        @Pattern(regexp = "https?://.+", message = "썸네일은 http(s) URL이어야 합니다") String thumbnailUrl,
        @NotNull @Schema(description = "true면 공개, false면 비공개. 한 번 발행한 글은 처음 발행일을 유지한다")
        Boolean publish,
        @Schema(description = "헤더 대신 바디로 인증할 때만 쓴다", accessMode = Schema.AccessMode.WRITE_ONLY) String apiKey) {

    @Override
    public String toString() {
        // 로그에 키가 찍히지 않게 한다
        return "PostUpdateRequest[title=" + title + ", publish=" + publish + "]";
    }
}
