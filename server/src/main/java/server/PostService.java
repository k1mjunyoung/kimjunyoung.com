package server;

import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import server.dto.AdjacentPostsResponse;
import server.dto.PostCreateRequest;
import server.dto.PostResponse;
import server.dto.PostSummaryResponse;
import server.dto.PostUpdateRequest;
import server.exception.DuplicateSlugException;
import server.exception.PostNotFoundException;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostService {

    private static final Pageable FIRST = PageRequest.of(0, 1);

    private final PostRepository postRepository;

    public List<PostSummaryResponse> getPosts() {
        return postRepository.findByIsPublishedTrueAndDeletedAtIsNullOrderByPublishedAtDescIdDesc()
                .stream()
                .map(PostSummaryResponse::from)
                .toList();
    }

    public PostResponse getPost(String slug) {
        return PostResponse.from(findPublished(slug));
    }

    public AdjacentPostsResponse getAdjacentPosts(String slug) {
        Post post = findPublished(slug);
        PostSummaryResponse newer = postRepository.findNewer(post.getPublishedAt(), post.getId(), FIRST)
                .stream().findFirst().map(PostSummaryResponse::from).orElse(null);
        PostSummaryResponse older = postRepository.findOlder(post.getPublishedAt(), post.getId(), FIRST)
                .stream().findFirst().map(PostSummaryResponse::from).orElse(null);
        return new AdjacentPostsResponse(newer, older);
    }

    @Transactional
    public PostResponse createPost(PostCreateRequest request) {
        String slug = request.slug().strip();
        // slug는 unique라 삭제된 글(deleted_at)과도 겹치면 안 된다
        if (postRepository.existsBySlug(slug)) {
            log.warn("[slug 중복] slug={}", slug);
            throw new DuplicateSlugException(slug);
        }
        Post post = Post.builder()
                .title(request.title().strip())
                .slug(slug)
                .description(blankToNull(request.description()))
                .tags(normalizeTags(request.tags()))
                .content(request.content())
                .thumbnailUrl(blankToNull(request.thumbnailUrl()))
                .build();
        if (Boolean.TRUE.equals(request.publish())) {
            post.publish(Instant.now());
        }
        try {
            // flush해서 동시 요청으로 unique 위반이 나면 여기서 409로 바꾼다
            Post saved = postRepository.saveAndFlush(post);
            log.info("[글 작성] id={} slug={} published={}", saved.getId(), saved.getSlug(), saved.isPublished());
            return PostResponse.from(saved);
        } catch (DataIntegrityViolationException e) {
            log.warn("[slug 중복] slug={} reason=concurrent_insert", slug);
            throw new DuplicateSlugException(slug);
        }
    }

    @Transactional
    public PostResponse updatePost(String slug, PostUpdateRequest request) {
        Post post = findNotDeleted(slug);

        post.update(
                request.title().strip(),
                blankToNull(request.description()),
                normalizeTags(request.tags()),
                request.content(),
                blankToNull(request.thumbnailUrl())
        );

        if (request.publish() && !post.isPublished()) {
            post.publish(post.getPublishedAt() != null ? post.getPublishedAt() : Instant.now());
        } else if (!request.publish() && post.isPublished()) {
            post.unpublish();
        }

        // 변경 감지는 원래 커밋 때 flush된다. 그 전에 응답을 만들면 @PreUpdate가 아직 안 돌아서
        // updatedAt이 옛날 값이다. 그래서 여기서 먼저 flush한다
        postRepository.flush();
        log.info("[글 수정] id={} slug={} published={}", post.getId(), post.getSlug(), post.isPublished());
        return PostResponse.from(post);
    }

    /** 소프트 삭제. 응답 본문이 없어서 flush 없이 커밋 때 변경 감지에 맡긴다 */
    @Transactional
    public void deletePost(String slug) {
        Post post = findNotDeleted(slug);
        post.softDelete();
        log.info("[글 삭제] id={} slug={}", post.getId(), post.getSlug());
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    /** 앞뒤 공백 제거, 빈 값과 중복 제거 (순서 유지) */
    private static List<String> normalizeTags(List<String> tags) {
        if (tags == null) {
            return List.of();
        }
        return tags.stream()
                .filter(t -> t != null && !t.isBlank())
                .map(String::strip)
                .distinct()
                .toList();
    }

    private Post findPublished(String slug) {
        return postRepository.findBySlugAndIsPublishedTrueAndDeletedAtIsNull(slug)
                .orElseThrow(() -> {
                    // 삭제·비공개 글의 예전 주소, client 빌드 때도 정상적으로 나온다
                    log.debug("[글 없음] slug={}", slug);
                    return new PostNotFoundException(slug);
                });
    }

    /** 수정·삭제용. 비공개 글도 찾고, 삭제된 글은 없는 것으로 본다 */
    private Post findNotDeleted(String slug) {
        return postRepository.findBySlugAndDeletedAtIsNull(slug)
                .orElseThrow(() -> {
                    log.warn("[글 없음] slug={}", slug);
                    return new PostNotFoundException(slug);
                });
    }
}
