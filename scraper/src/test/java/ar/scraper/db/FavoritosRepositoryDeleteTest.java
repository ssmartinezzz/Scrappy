package ar.scraper.db;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Epic("Persistence")
@Feature("Favoritos")
@Story("A failed delete reaches the caller")
@DisplayName("FavoritosRepository — delete")
class FavoritosRepositoryDeleteTest {

    private static final UUID USUARIO = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final String URL = "https://tienda.test/p/1";

    private final DataSource dataSource = mock(DataSource.class);

    @Test
    @DisplayName("an unreachable database is not reported as a delete")
    void connectionFailurePropagates() throws SQLException {
        when(dataSource.getConnection()).thenThrow(new SQLException("connection refused"));
        FavoritosRepository repo = new FavoritosRepository(dataSource);

        assertThatThrownBy(() -> repo.eliminarFavorito(USUARIO, URL)).isInstanceOf(DataAccessException.class);
    }

    @Test
    @DisplayName("a rejected statement is not reported as a delete")
    void statementFailurePropagates() throws SQLException {
        givenAStatement(mock(PreparedStatement.class), new SQLException("rejected", "42501"));
        FavoritosRepository repo = new FavoritosRepository(dataSource);

        assertThatThrownBy(() -> repo.eliminarFavorito(USUARIO, URL)).isInstanceOf(DataAccessException.class);
    }

    @Test
    @DisplayName("deleting a favorite that is not there is not an error")
    void missingRowIsNotAnError() throws SQLException {
        givenAStatement(mock(PreparedStatement.class), null);
        FavoritosRepository repo = new FavoritosRepository(dataSource);

        assertThatCode(() -> repo.eliminarFavorito(USUARIO, URL)).doesNotThrowAnyException();
    }

    private void givenAStatement(PreparedStatement statement, SQLException failure) throws SQLException {
        Connection connection = mock(Connection.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenReturn(statement);
        if (failure == null) when(statement.executeUpdate()).thenReturn(0);
        else when(statement.executeUpdate()).thenThrow(failure);
    }
}
