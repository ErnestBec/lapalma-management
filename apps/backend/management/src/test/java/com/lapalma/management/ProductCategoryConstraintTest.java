package com.lapalma.management;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers
class ProductCategoryConstraintTest {

    @Container
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    @BeforeAll
    static void applyMigrations() {
        Flyway flyway = Flyway.configure()
                .dataSource(
                        postgres.getJdbcUrl(),
                        postgres.getUsername(),
                        postgres.getPassword())
                .locations("classpath:db/migration")
                .load();

        flyway.migrate();
    }

    @Test
    void shouldStartPostgresContainer() {
        assertTrue(postgres.isRunning());
    }

    @Test
    void shouldConnectToMigratedDatabase() throws SQLException {

        try (Connection connection = DriverManager.getConnection(
                postgres.getJdbcUrl(),
                postgres.getUsername(),
                postgres.getPassword())) {

            assertFalse(connection.isClosed());
        }
    }

    @Test
    void shouldRequireProductCategoryInSchema() throws SQLException {
        String sql = """
                    SELECT is_nullable
                    FROM information_schema.columns
                    WHERE table_schema = 'lapalma'
                        AND table_name = 'product'
                        AND column_name = 'category_id'
                """;

        try (
                Connection connection = DriverManager.getConnection(
                        postgres.getJdbcUrl(),
                        postgres.getUsername(),
                        postgres.getPassword());

                Statement statement = connection.createStatement();

                ResultSet result = statement.executeQuery(sql)) {
            assertTrue(result.next());

            assertEquals("NO", result.getString("is_nullable"));

            assertFalse(result.next());
        }

    }

    @Test
    void shouldInsertValidUnit() throws SQLException {

        String sql = """
                    INSERT INTO lapalma.unit
                        (code, name, dimension, factor_to_dimension_base)
                    VALUES
                        ('UNIT_S002_L', 'Litro de prueba', 'VOLUME', 1)
                    RETURNING id
                """;

        try (
                Connection connection = DriverManager.getConnection(
                        postgres.getJdbcUrl(),
                        postgres.getUsername(),
                        postgres.getPassword());

                Statement statement = connection.createStatement();

                ResultSet result = statement.executeQuery(sql)) {
            assertTrue(result.next());

            UUID uuid = result.getObject("id", UUID.class);

            assertNotNull(uuid);
            assertFalse(result.next());
        }
    }

    @Test
    void shouldRejectProductWithoutCategory() throws Exception {
        // ARRANGE: conectar con PostgreSQL
        try (
                Connection connection = DriverManager.getConnection(
                        postgres.getJdbcUrl(),
                        postgres.getUsername(),
                        postgres.getPassword());

                Statement statement = connection.createStatement();) {
            // ARRANGE: crear un unidad válida
            String insertUnit = """
                        INSERT INTO lapalma.unit
                            (code, name, dimension, factor_to_dimension_base)
                        VALUES
                            ('UNIT_CAT_NN', 'Unidad de prueba', 'COUNT', 1)
                        RETURNING id
                    """;

            UUID unUuid;

            try (ResultSet result = statement.executeQuery(insertUnit)) {
                assertTrue(result.next());

                unUuid = result.getObject("id", UUID.class);

                assertNotNull(unUuid);
            }

            String insertProduct = """
                        INSERT INTO lapalma.product
                            (category_id, base_unit_id, sku, name)
                        VALUES
                        (NULL, ?, ?, ?)
                    """;

            try (PreparedStatement prepared = connection.prepareStatement(insertProduct)) {
                prepared.setObject(1, unUuid);
                prepared.setString(2, "TEST-SIN-CATEGORIA");
                prepared.setString(3, "Producto de prueba");

                SQLException exception = assertThrows(SQLException.class,
                        // Act
                        () -> prepared.executeUpdate());

                // Assert
                assertEquals("23502", exception.getSQLState());
            }
        }

    }

    @Test
    void shouldAllowProductWithValidCategory() throws SQLException {
        String insertCategory = """
                    INSERT INTO lapalma.category (name)
                    VALUES('Categoria de prueba S002')
                    RETURNING id
                """;

        String insertUnit = """
                    INSERT INTO lapalma.unit
                    (code, name, dimension, factor_to_dimension_base)
                    VALUES
                        ('UNIT_VALID_CAT_01',
                        'Unidad para producto valido',
                        'COUNT', 1)
                    RETURNING id
                """;

        try (
                Connection connection = DriverManager.getConnection(
                        postgres.getJdbcUrl(),
                        postgres.getUsername(),
                        postgres.getPassword());
                Statement statement = connection.createStatement();) {

            // Arrange 1: Crear categoria
            UUID categoryId;

            try (ResultSet result = statement.executeQuery(insertCategory)) {

                assertTrue(result.next());
                categoryId = result.getObject("id", UUID.class);
                assertNotNull(categoryId);
                assertFalse(result.next());
            }

            // Arrange 2: Crear unidad
            UUID unitId;
            try (ResultSet result = statement.executeQuery(insertUnit)) {

                assertTrue(result.next());
                unitId = result.getObject("id", UUID.class);
                assertNotNull(unitId);
                assertFalse(result.next());
            }

            String insertProduct = """
                    INSERT INTO lapalma.product
                        (category_id, base_unit_id, sku, name)
                    VALUES (?, ?, ?, ?)
                    """;

            try (PreparedStatement prepared = connection.prepareStatement(insertProduct)) {
                prepared.setObject(1, categoryId);
                prepared.setObject(2, unitId);
                prepared.setObject(3, "TEST-PRODUCTO-VALIDO");
                prepared.setObject(4, "Producto con categoria");

                int rowsinserted = prepared.executeUpdate();

                assertEquals(1, rowsinserted);
            }
        }

    }

    @Test
    void shouldRejectProductWithUnknownCategory() throws SQLException {

        String insertUnit = """
                    INSERT INTO lapalma.unit
                        (code, name, dimension, factor_to_dimension_base)
                    VALUES
                        ('UNIT_FK_CAT_01', 'Unidad para prueba FK', 'COUNT', 1)
                    RETURNING id;
                """;

        try (
                Connection connection = DriverManager.getConnection(
                        postgres.getJdbcUrl(),
                        postgres.getUsername(),
                        postgres.getPassword());
                Statement statement = connection.createStatement();) {
            // ARRANGE: preparar la unidad existente
            UUID unitId;

            try (ResultSet result = statement.executeQuery(insertUnit)) {
                assertTrue(result.next());

                unitId = result.getObject("id", UUID.class);

                assertNotNull(unitId);
            }

            // ARRANGE: crear un UUID sin registrar una categoria
            UUID unknownCategoryId = UUID.randomUUID();

            String insertProduct = """
                        INSERT INTO lapalma.product
                        (category_id, base_unit_id, sku, name)
                        VALUES (?, ?, ?, ?)
                    """;

            try (PreparedStatement prepared = connection.prepareStatement(insertProduct)) {

                prepared.setObject(1, unknownCategoryId);
                prepared.setObject(2, unitId);
                prepared.setString(3, "TEST-PRODUCTO-CATEGORY-ID-INEXISTENTE");
                prepared.setString(4, "Producto con categoria INEXISTENTE");

                SQLException exception = assertThrows(SQLException.class,
                        () -> prepared.executeUpdate());

                assertEquals("23503", exception.getSQLState());
            }

        }
    }

    @Test 
    void shouldRejectDuplicateCategoryName() throws SQLException{

        String insertCategory= """
            INSERT INTO lapalma.category (name)
            VALUES ('Higiene Unica S002')
        """;
    

        try(
            Connection connection = DriverManager.getConnection(
                postgres.getJdbcUrl(),
                postgres.getUsername(),
                postgres.getPassword()
            );

            Statement statement = connection.createStatement();
        ){
            //ARRANGE: Insertar la categoría original
            int rowsInserted = statement.executeUpdate(insertCategory);

            assertEquals(1, rowsInserted);

            String categoryWithSpacesAndUpperCaseLetters= """
                INSERT INTO lapalma.category (name)
                VALUES ('  HIGIENE UNICA S002  ')    
            """;

            //ACT:Insertar un nombre equivalente utilizando mayúsculas y espacios
            try (PreparedStatement preparedStatement = connection.prepareStatement(categoryWithSpacesAndUpperCaseLetters)) {
                SQLException sqlException = assertThrows(SQLException.class, 
                    ()-> preparedStatement.executeUpdate()
                );    
                
            //ASSERT: comprobar el error SQLSTATE 23505
            assertEquals("23505", sqlException.getSQLState());

            }
        }

    }

    @ParameterizedTest 
    @ValueSource (strings = {"", "  "})
    void shouldRejectCategoryNameWithOnlySpaces(String invalidName) throws SQLException{
        String insertCategory = """
            INSERT INTO lapalma.category (name)
            VALUES(?)
            """;
        
            try(
                Connection connection = DriverManager.getConnection(
                    postgres.getJdbcUrl(),
                    postgres.getUsername(),
                    postgres.getPassword()   
                );

                PreparedStatement preparedStatement = connection.prepareStatement(insertCategory)
            ){
                //ARRANGE: Preparar un nombre inválido
                preparedStatement.setString(1, invalidName);

                //ACT: Intentar insertar la categoría
                SQLException exception = assertThrows(
                    SQLException.class, 
                    ()-> preparedStatement.executeUpdate()
                );

                //ASSERT: Comprobar que falló por las restricción CHECK
                assertEquals("23514", exception.getSQLState());
            }

    }
}
