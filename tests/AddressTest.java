import com.zhaitos.mobile.Address;
import java.util.Objects;

public class AddressTest {
    private static void check(String input, String expected) {
        String actual = Address.resolve(input);
        if (!Objects.equals(actual, expected)) throw new AssertionError(input + ": " + actual);
    }
    public static void main(String[] args) {
        check("example.com", "https://example.com");
        check("example.com:8443/path", "https://example.com:8443/path");
        check("http://localhost:8080", "http://localhost:8080");
        check("  dos palabras  ", "https://duckduckgo.com/?q=dos+palabras");
        check("cafe & te", "https://duckduckgo.com/?q=cafe+%26+te");
        check("javascript:alert(1)", null);
        check("file:///etc/passwd", null);
        check("https://user@example.com", null);
        check("https://example.com:65536", null);
        check("example.com\nother.com", null);
        check(" ", null);
        check("a".repeat(4097), null);
        System.out.println("12 pruebas de direcciones superadas");
    }
}
