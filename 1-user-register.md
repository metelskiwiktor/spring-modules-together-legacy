# Etap 1: Rejestracja użytkownika (Legacy - bez Spring)

## Cel aplikacji

Aplikacja demonstracyjna pokazująca różnice między "legacy" podejściem (bez frameworków) a nowoczesnym rozwiązaniem ze Spring Boot. W etapie 1 tworzymy podstawowy system rejestracji użytkowników używając tylko czystych servletów, JDBC API i ręcznego zarządzania zależnościami.

## Co zostało wykonane

- Stworzono prostą REST API do rejestracji użytkowników
- Użytkownicy są przechowywani w pamięci (ArrayList)
- Użyto wzorca Repository z interfejsem (przygotowanie na etap 2)
- Walidacja danych wejściowych
- Obsługa błędów (duplikaty username/email)
- Serializacja/deserializacja JSON przez Jackson
- Deploy na Tomcat przez Maven plugin

## Kluczowe fragmenty kodu

### 1. Model - `User.java`
```java
public class User {
    private Long id;
    private String username;
    private String password;
    private String email;
    // getters, setters, constructors
}
```
Prosty POJO bez adnotacji. Wszystkie pola muszą mieć gettery/settery bo Jackson ich używa do serializacji.

### 2. Repository Pattern - `UserRepository.java`
```java
public interface UserRepository {
    User save(User user);
    User findByUsername(String username);
    boolean existsByUsername(String username);
    boolean existsByEmail(String email);
}
```
Interfejs oddziela logikę biznesową od implementacji storage. W etapie 2 łatwo zamienimy implementację in-memory na H2.

### 3. In-Memory Storage - `InMemoryUserRepository.java`
```java
public class InMemoryUserRepository implements UserRepository {
    private static InMemoryUserRepository instance;
    private final List<User> users = new ArrayList<>();
    private final AtomicLong idGenerator = new AtomicLong(1);

    public static synchronized InMemoryUserRepository getInstance() {
        if (instance == null) {
            instance = new InMemoryUserRepository();
        }
        return instance;
    }
}
```
**Problemy legacy:**
- Ręczny Singleton pattern (synchronization overhead)
- Brak dependency injection - tight coupling
- Ręczne generowanie ID przez AtomicLong
- Dane w pamięci - gubimy wszystko po restarcie

### 4. Servlet - `RegisterServlet.java`
```java
@WebServlet("/api/register")
public class RegisterServlet extends HttpServlet {
    private UserRepository userRepository;
    private ObjectMapper objectMapper;

    @Override
    public void init() throws ServletException {
        userRepository = InMemoryUserRepository.getInstance();
        objectMapper = new ObjectMapper();
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) {
        // Manual JSON parsing
        User user = objectMapper.readValue(request.getReader(), User.class);

        // Manual validation
        Map<String, String> errors = validateUser(user);

        // Manual business logic
        if (userRepository.existsByUsername(user.getUsername())) {
            // return error
        }

        // Manual response building
        response.setStatus(HttpServletResponse.SC_CREATED);
        objectMapper.writeValue(response.getWriter(), responseBody);
    }
}
```
**Problemy legacy:**
- Ręczna deserializacja JSON w każdym endpoincie
- Ręczne ustawianie statusów HTTP i content-type
- Walidacja wbudowana w servlet (nie da się reużyć)
- Brak automatycznego exception handling
- Ręczne zarządzanie ObjectMapper (każdy servlet tworzy własny)

### 5. Web Configuration - `web.xml`
```xml
<web-app xmlns="https://jakarta.ee/xml/ns/jakartaee" version="6.0">
    <display-name>Spring Legacy Demo</display-name>
</web-app>
```
Minimalna konfiguracja dla czystego REST API. Servlet używa `@WebServlet` więc nie musimy go deklarować w XML.

### 6. Maven Configuration - `pom.xml`
```xml
<packaging>war</packaging>
<dependencies>
    <dependency>
        <groupId>jakarta.servlet</groupId>
        <artifactId>jakarta.servlet-api</artifactId>
        <scope>provided</scope>
    </dependency>
    <dependency>
        <groupId>com.fasterxml.jackson.core</groupId>
        <artifactId>jackson-databind</artifactId>
    </dependency>
</dependencies>
```
**Uwaga:** Packaging `war` jest wymagane dla Tomcat. Servlet API jest `provided` bo Tomcat już go dostarcza.

## Uruchomienie

```bash
mvn clean package
mvn tomcat7:run
```

Aplikacja startuje na `http://localhost:8080`

## Testowanie API

```bash
# Rejestracja użytkownika
curl -X POST http://localhost:8080/api/register \
  -H "Content-Type: application/json" \
  -d '{"username":"john","password":"password123","email":"john@example.com"}'

# Response:
{
  "id": 1,
  "username": "john",
  "email": "john@example.com",
  "message": "User registered successfully"
}
```

## Co dalej? (Etap 2)

W następnym etapie zamienimy `InMemoryUserRepository` na implementację z prawdziwą bazą H2.
