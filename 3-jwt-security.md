# Faza 3: JWT Security i Login

## Co zostalo zrobione?

W tej fazie dodalismy:
1. **Password Hashing** - BCrypt do hashowania hasel (12 rund)
2. **JWT Authentication** - Tokeny JWT z 24-godzinna waznoscia
3. **LoginServlet** - Endpoint do logowania i generowania tokenow
4. **AuthFilter** - Filtr do walidacji tokenow JWT
5. **ProfileServlet** - Chroniony endpoint wymagajacy autentykacji

## Struktura kodu

### 1. PasswordUtil - Hashowanie hasel
```java
public class PasswordUtil {
    private static final int BCRYPT_ROUNDS = 12;

    public static String hashPassword(String plainPassword) {
        return BCrypt.hashpw(plainPassword, BCrypt.gensalt(BCRYPT_ROUNDS));
    }

    public static boolean checkPassword(String plainPassword, String hashedPassword) {
        return BCrypt.checkpw(plainPassword, hashedPassword);
    }
}
```

### 2. JwtUtil - Generowanie i walidacja tokenow
```java
public class JwtUtil {
    private static final String SECRET_KEY = "my-very-secret-key-...";
    private static final long EXPIRATION_TIME = 86400000; // 24h

    public static String generateToken(String username) { ... }
    public static String getUsernameFromToken(String token) { ... }
    public static boolean validateToken(String token) { ... }
    public static boolean isTokenExpired(String token) { ... }
}
```
**Uwaga**: SECRET_KEY jest hardkodowany w kodzie. W produkcji powinien byc w zmiennych srodowiskowych.

### 3. LoginServlet - Autentykacja
```java
protected void doPost(HttpServletRequest request, HttpServletResponse response) {
    // Parsowanie JSON
    Map<String, String> loginRequest = objectMapper.readValue(request.getReader(), Map.class);
    String username = loginRequest.get("username");
    String password = loginRequest.get("password");

    // Walidacja
    if (username == null || username.trim().isEmpty()) { ... }

    // Wyszukanie usera
    User user = userRepository.findByUsername(username);

    // Sprawdzenie hasla
    if (!PasswordUtil.checkPassword(password, user.getPassword())) { ... }

    // Generowanie tokenu
    String token = JwtUtil.generateToken(username);

    // Odpowiedz JSON
    objectMapper.writeValue(response.getWriter(),
        Map.of("token", token, "username", username, "message", "Login successful"));
}
```

### 4. AuthFilter - Walidacja JWT
```java
public class AuthFilter implements Filter {
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) {
        HttpServletRequest httpRequest = (HttpServletRequest) request;

        // Wyciaganie naglowka Authorization
        String authHeader = httpRequest.getHeader("Authorization");

        // Parsowanie "Bearer "
        String token = authHeader.substring(7);

        // Walidacja tokenu
        if (!JwtUtil.validateToken(token)) {
            // zwroc blad
        }

        // Ekstrakcja username
        String username = JwtUtil.getUsernameFromToken(token);
        httpRequest.setAttribute("username", username);

        chain.doFilter(request, response);
    }
}
```

### 5. Konfiguracja w web.xml
```xml
<!-- LoginServlet -->
<servlet>
    <servlet-name>LoginServlet</servlet-name>
    <servlet-class>pl.wiktor.servlet.LoginServlet</servlet-class>
</servlet>
<servlet-mapping>
    <servlet-name>LoginServlet</servlet-name>
    <url-pattern>/api/login</url-pattern>
</servlet-mapping>

<!-- ProfileServlet -->
<servlet>
    <servlet-name>ProfileServlet</servlet-name>
    <servlet-class>pl.wiktor.servlet.ProfileServlet</servlet-class>
</servlet>
<servlet-mapping>
    <servlet-name>ProfileServlet</servlet-name>
    <url-pattern>/api/profile</url-pattern>
</servlet-mapping>

<!-- Filtr autentykacji -->
<filter>
    <filter-name>AuthFilter</filter-name>
    <filter-class>pl.wiktor.filter.AuthFilter</filter-class>
</filter>
<filter-mapping>
    <filter-name>AuthFilter</filter-name>
    <url-pattern>/api/profile</url-pattern>
</filter-mapping>
```

## Testowanie

### 1. Rejestracja uzytkownika
```bash
curl -X POST http://localhost:8081/api/register \
  -H "Content-Type: application/json" \
  -d '{"username":"testuser","password":"password123","email":"test@example.com"}'
```
Odpowiedz:
```json
{"id":1,"message":"User registered successfully","email":"test@example.com","username":"testuser"}
```

### 2. Logowanie
```bash
curl -X POST http://localhost:8081/api/login \
  -H "Content-Type: application/json" \
  -d '{"username":"testuser","password":"password123"}'
```
Odpowiedz:
```json
{
  "token":"eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJ0ZXN0dXNlciIsImlhdCI6MTc2MjE4NzY5MiwiZXhwIjoxNzYyMjc0MDkyfQ.Bd45igCRYZY74SCEtOlldrkcALxmSM4kG5qVcBPxCmI",
  "username":"testuser",
  "message":"Login successful"
}
```

### 3. Dostep do chronionego endpointu BEZ tokenu
```bash
curl -X GET http://localhost:8081/api/profile
```
Odpowiedz:
```json
{"error":"Missing or invalid Authorization header"}
```

### 4. Dostep do chronionego endpointu Z tokenem
```bash
curl -X GET http://localhost:8081/api/profile \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJ0ZXN0dXNlciIsImlhdCI6MTc2MjE4NzY5MiwiZXhwIjoxNzYyMjc0MDkyfQ.Bd45igCRYZY74SCEtOlldrkcALxmSM4kG5qVcBPxCmI"
```
Odpowiedz:
```json
{"id":1,"email":"test@example.com","username":"testuser"}
```

## Kluczowe obserwacje

### 1. Konfiguracja web.xml
- Kazdy servlet i filtr wymaga deklaracji w XML
- Filter mapping okresla, ktore URL-e sa chronione
- Dla wielu endpointow trzeba dodawac wiele `<filter-mapping>`

### 2. Singletony
- Uzywamy wzorca Singleton dla repository i util classes
- Brak dependency injection - wszystko tworzymy recznie
- `H2UserRepository.getInstance()`, `DatabaseConfig.getInstance()`

### 3. Reczna obsluga JSON
- Uzywamy Jackson do parsowania i serializacji
- Trzeba recznie tworzyc `ObjectMapper` w kazdym servlecie
- Recznie budujemy odpowiedzi z `Map.of(...)`

### 4. Hardkodowane wartosci
- SECRET_KEY w kodzie (powinien byc w zmiennych srodowiskowych)
- Connection string do bazy w kodzie

### 5. Brak dependency injection
- Kazdy servlet sam tworzy swoje zaleznosci w metodzie `init()`
- Duplikacja kodu (np. `objectMapper = new ObjectMapper()` w kazdym servlecie)
