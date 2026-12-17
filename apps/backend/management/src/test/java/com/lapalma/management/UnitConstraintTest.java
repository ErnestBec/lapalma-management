package com.lapalma.management;


import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Testcontainers 
class UnitConstraintTest{

    @Container
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");
    
    @BeforeAll 
    static void applyMigrations(){
        Flyway flyway = Flyway.configure()
            .dataSource(
                postgres.getJdbcUrl(),
                postgres.getUsername(),
                postgres.getPassword()
            )
            .locations("classpath:db/migration")
            .load();

        flyway.migrate();
    }

    @Test 
    void shouldConnectToMigratedDatabse() throws SQLException{

        try( Connection connection = DriverManager.getConnection(
            postgres.getJdbcUrl(),
            postgres.getUsername(),
            postgres.getPassword()
        )){
            assertFalse(connection.isClosed());
        }
    }

    @ParameterizedTest 
    @ValueSource (strings = {"", "  "})
    void shouldRejectBlankUnitCode(String invalidCode) throws SQLException{

        String insertunit = """
            INSERT INTO lapalma.unit
                (code, name, dimension, factor_to_dimension_base)
            VALUES(?, 'Unidad de prueba', 'COUNT', 1)
        """;

        try(Connection connection = DriverManager.getConnection(
            postgres.getJdbcUrl(),
            postgres.getUsername(),
            postgres.getPassword()
        );
        
        PreparedStatement prepared = connection.prepareStatement(insertunit);
    ){

        //ARRANGE: Asignar un código inválido
        prepared.setString(1, invalidCode);

        //ACT: Intentar insertar la unidad
        SQLException exception = assertThrows(SQLException.class, 
            ()-> prepared.executeUpdate()
        );

        //ASSERT: Verificar violación de CHECK
        assertEquals("23514", exception.getSQLState());
        }
    }

    @ParameterizedTest 
    @ValueSource (strings = {"", "  "})
    void shouldRejectBlankUnitName(String invalidName) throws SQLException{

        String insertUnit = """
            INSERT INTO lapalma.unit
                (code, name, dimension, factor_to_dimension_base)
            VALUES ('UNIT_NAME_BLANK_01', ?, 'COUNT', 1)
        """;


        try(Connection connection = DriverManager.getConnection(
            postgres.getJdbcUrl(),
            postgres.getUsername(),
            postgres.getPassword()
        );
        PreparedStatement preparedStatement = connection.prepareStatement(insertUnit)
        ){
            //ARRANGE : Asignar invalidName al parámetro 1.
            preparedStatement.setString(1, invalidName);
            
            //ACT: Ejecutar el INSERT con assertThrows.
            SQLException exception = assertThrows(
                SQLException.class, 
                ()-> preparedStatement.executeUpdate()
            );

            // ASSERT: Comprobar que el SQLSTATE sea 23514.
            assertEquals("23514", exception.getSQLState());

        }

    }

    @Test 
    void shouldRejectDuplicateNormalizedUnitCode() throws SQLException{
        String insertUnit = """
            INSERT INTO lapalma.unit 
                (code, name, dimension, factor_to_dimension_base)
            VALUES ('UNIT_DP_01', 'Unidad original', 'COUNT', 1)
        """;

        try(Connection connection = DriverManager.getConnection(
            postgres.getJdbcUrl(),
            postgres.getUsername(),
            postgres.getPassword()
            );
            
            Statement statement = connection.createStatement();
        ){
            //ARRANGE: insertar una unidad válida
            int rowInserted = statement.executeUpdate(insertUnit);

            assertEquals(1, rowInserted);

            //ACT: Insertar un código equivalente
            String repeatCodeInsert = """
                INSERT INTO lapalma.unit
                    (code, name, dimension, factor_to_dimension_base)
                VALUES (' unit_dp_01 ', 'Unidad copia', 'COUNT', 1)
            """;

            
            SQLException sqlException = assertThrows(SQLException.class, 
                ()-> statement.execute(repeatCodeInsert)
            );
            
            //ASSERT: Comprobar que constraint funciona

            assertEquals("23505", sqlException.getSQLState());
        }
    }
    
}
