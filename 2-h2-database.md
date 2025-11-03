# Etap 2: Dodanie bazy danych H2 (Legacy - bez Spring)

## Cel

Zamiana in-memory ArrayList na prawdziwą bazę danych H2. Pokazuje jak wzorzec Repository ułatwia wymianę implementacji storage, ale też jak wiele ręcznej pracy wymaga zarządzanie bazą danych bez Spring Data JPA.

## Co zostało zmienione

- Dodano `DatabaseConfig` - singleton zarządzający połączeniem do H2
- Utworzono `H2UserRepository` - implementacja `UserRepository` używająca JDBC
- Zaktualizowano `RegisterServlet` do używania H2UserRepository zamiast InMemoryUserRepository
- Dodano konfigurację servlet w `web.xml` (Tomcat 7 ma problemy z @WebServlet przez module-info)

## Kluczowe fragmenty kodu

### 1. Database Configuration - `DatabaseConfig.java`
```java
public class DatabaseConfig {
    private static final String JDBC_URL = "jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1";
    private static DatabaseConfig instance;
    private Connection connection;

    private DatabaseConfig() {
        try {
            Class.forName("org.h2.Driver");
            this.connection = DriverManager.getConnection(JDBC_URL, "sa", "");
            initializeDatabase();
        } catch (ClassNotFoundException | SQLException e) {
            throw new RuntimeException("Failed to initialize database", e);
        }
    }

    private void initializeDatabase() {
        String createTableSQL = """
            CREATE TABLE IF NOT EXISTS users (
                id BIGINT AUTO_INCREMENT PRIMARY KEY,
                username VARCHAR(50) NOT NULL UNIQUE,
                password VARCHAR(255) NOT NULL,
                email VARCHAR(100) NOT NULL UNIQUE
            )
        """;
        // execute SQL...
    }
}
```

**Problemy legacy:**
- Ręczne ładowanie driver przez `Class.forName()` (dawny JDBC standard)
- Ręczne zarządzanie connection poolingiem (tu brak - używamy jednego Connection!)
- Singleton pattern dla DatabaseConfig
- Ręczne pisanie SQL DDL
- Brak migracji - schema w kodzie
- Connection może być "stale" - brak health checku

### 2. H2 Repository Implementation - `H2UserRepository.java`
```java
public class H2UserRepository implements UserRepository {
    private static H2UserRepository instance;
    private final DatabaseConfig databaseConfig;

    @Override
    public User save(User user) {
        String sql = "INSERT INTO users (username, password, email) VALUES (?, ?, ?)";

        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            pstmt.setString(1, user.getUsername());
            pstmt.setString(2, user.getPassword());
            pstmt.setString(3, user.getEmail());

            int affectedRows = pstmt.executeUpdate();

            try (ResultSet generatedKeys = pstmt.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    user.setId(generatedKeys.getLong(1));
                }
            }

            return user;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to save user", e);
        }
    }
}
```

**Problemy legacy:**
- Ręczne pisanie wszystkich SQL queries
- Ręczne mapowanie ResultSet → Object (row mapper)
- Każda metoda wymaga try-catch-finally lub try-with-resources
- Ręczne ustawianie parametrów przez indeksy (podatne na błędy)
- Brak type safety - SQLException dopiero w runtime
- Duplikacja kodu dla podobnych operacji
- Konwersja checked SQLException na RuntimeException
- Brak cachingu, lazy loading, dirty checking

### 3. Servlet Update - `RegisterServlet.java`
```java
@Override
public void init() throws ServletException {
    userRepository = H2UserRepository.getInstance();  // Była: InMemoryUserRepository
    objectMapper = new ObjectMapper();
}
```

**Sukces wzorca Repository:**
- Zmiana z ArrayList na H2 wymaga zmiany tylko jednej linii
- Servlet nie wie i nie musi wiedzieć o implementacji storage
- To pokazuje siłę abstrakcji i separation of concerns

### 4. Web.xml Configuration
```xml
<servlet>
    <servlet-name>RegisterServlet</servlet-name>
    <servlet-class>pl.wiktor.servlet.RegisterServlet</servlet-class>
</servlet>

<servlet-mapping>
    <servlet-name>RegisterServlet</servlet-name>
    <url-pattern>/api/register</url-pattern>
</servlet-mapping>
```

**Dlaczego web.xml zamiast @WebServlet?**
Tomcat 7 ma problemy z przetwarzaniem module-info z nowszych bibliotek (Jackson, Logback). Errors "Invalid byte tag in constant pool: 19" powodują że annotation scanning nie działa poprawnie. Deklaracja w XML to workaround.

## Uruchomienie

```bash
mvn clean package
mvn tomcat7:run
```

## Testowanie

```bash
# Zarejestruj użytkownika
curl -X POST http://localhost:8080/api/register \
  -H "Content-Type: application/json" \
  -d '{"username":"alice","password":"secret123","email":"alice@example.com"}'

# Response:
{
  "id": 1,
  "username": "alice",
  "email": "alice@example.com",
  "message": "User registered successfully"
}

# Próba duplikatu username (powinien dać błąd)
curl -X POST http://localhost:8080/api/register \
  -H "Content-Type: application/json" \
  -d '{"username":"alice","password":"other","email":"alice2@example.com"}'

# Response:
{
  "error": "Username already exists"
}
```
