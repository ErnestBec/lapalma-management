package com.lapalma.management;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

//Activa la extención de Junit que administra el ciclo de vida de los contenedores
@Testcontainers 
class SqlConstraintsLearningTest {

    //Crea una nuevo contenedor con la versión de postgres dada 
    //Indica cual contenedor debe de iniciar y finalizar la extensión
    @Container 
    //Como la variable es static, el contenedor se comparte durante la ejecución de los mpetodos de esa clase de pruebas
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    //Identifica el método como una prueba JUnit
    @Test 
    void shouldValidateSqlConstraints() throws SQLException{

        try (
            Connection connection = DriverManager.getConnection(
                postgres.getJdbcUrl(),
                postgres.getUsername(),
                postgres.getPassword()
            ); 
            Statement statement = connection.createStatement()
        ){

            //Creamos las tablas para la prueba
            statement.execute("""
                CREATE TABLE categoria_ejemplo (
                    id INTEGER PRIMARY KEY,
                    nombre VARCHAR(100) NOT NULL UNIQUE
                )
            """);

            statement.execute("""
                CREATE TABLE producto_ejemplo (
                    id INTEGER PRIMARY KEY,
                    nombre VARCHAR(100) NOT NULL,
                    precio NUMERIC(10,2) NOT NULL
                        CHECK (precio >= 0),
                    categoria_id INTEGER NOT NULL
                        REFERENCES categoria_ejemplo(id)
                )   
            """);

            // Prueba, insertar datos válidos
            int categorias = statement.executeUpdate("""
                INSERT INTO categoria_ejemplo (id, nombre)
                VALUES(1, 'Limpieza')
            """);

            assertEquals(1, categorias);

            //Probar la violación de check
            SQLException checkError = assertThrows(SQLException.class,
                ()-> statement.executeUpdate("""
                    INSERT INTO producto_ejemplo (id, nombre, precio, categoria_id)
                    VALUES(1, 'Cloro', -45, 1)
                """)
            );

            assertEquals("23514", checkError.getSQLState());
            
            //Probar la violación de UNIQUE

            SQLException uniqueError = assertThrows(SQLException.class,
                () -> statement.executeUpdate("""
                    INSERT INTO categoria_ejemplo (id, nombre)
                    VALUES(1, 'Limpieza') 
                """)
            );

            assertEquals("23505", uniqueError.getSQLState());

            //Probar una violación de FOREING KEY
            SQLException fkError = assertThrows(SQLException.class, 
                ()-> statement.executeUpdate("""
                    INSERT INTO producto_ejemplo (id, nombre, precio, categoria_id)
                    VALUES(3, 'Suavizante', 20.00, 9)
                """)
            );

            assertEquals("23503", fkError.getSQLState());
        }
    }
}
