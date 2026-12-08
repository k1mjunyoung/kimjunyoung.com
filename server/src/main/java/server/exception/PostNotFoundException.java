package server.exception;

public class PostNotFoundException extends RuntimeException {

    public PostNotFoundException(String slug) {
        super("글을 찾을 수 없습니다: " + slug);
    }
}
