package com.linkup.database;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import javax.sql.DataSource;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.DatabasePopulatorUtils;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;

/**
 * Creates the database schema. The first starter project used different
 * column names. If that old database is empty, it is safe to recreate it.
 * If it contains data, startup stops rather than deleting that data.
 */
@Component
public class DatabaseInitializer implements ApplicationRunner {

    private final DataSource dataSource;

    public DatabaseInitializer(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void run(ApplicationArguments args) {
        prepareLegacyStarterDatabase();
        ResourceDatabasePopulator populator =
                new ResourceDatabasePopulator(new ClassPathResource("schema.sql"));
        populator.setContinueOnError(false);
        DatabasePopulatorUtils.execute(populator, dataSource);
    }

    private void prepareLegacyStarterDatabase() {
        try (Connection connection = dataSource.getConnection()) {
            if (!tableExists(connection, "Users")) {
                return;
            }

            if (columnExists(connection, "Users", "password_hash")) {
                return; // Already using the new schema.
            }

            long users = count(connection, "Users");
            long groups = tableExists(connection, "Groups") ? count(connection, "Groups") : 0;
            long members = tableExists(connection, "GroupMembers") ? count(connection, "GroupMembers") : 0;
            long messages = tableExists(connection, "Messages") ? count(connection, "Messages") : 0;

            if (users + groups + members + messages > 0) {
                throw new IllegalStateException(
                    "The existing linkup.db contains data from the old starter schema. "
                    + "It was not changed. Back it up and contact the team before migrating it."
                );
            }

            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA foreign_keys = OFF");
                statement.execute("DROP TABLE IF EXISTS Messages");
                statement.execute("DROP TABLE IF EXISTS GroupMembers");
                statement.execute("DROP TABLE IF EXISTS Groups");
                statement.execute("DROP TABLE IF EXISTS Users");
                statement.execute("PRAGMA foreign_keys = ON");
            }
        } catch (Exception exception) {
            if (exception instanceof IllegalStateException illegalStateException) {
                throw illegalStateException;
            }
            throw new IllegalStateException("Could not prepare the Linkup SQLite database.", exception);
        }
    }

    private boolean tableExists(Connection connection, String table) throws Exception {
        try (var statement = connection.prepareStatement(
                "SELECT 1 FROM sqlite_master WHERE type='table' AND lower(name)=lower(?)")) {
            statement.setString(1, table);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    private boolean columnExists(Connection connection, String table, String column) throws Exception {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("PRAGMA table_info('" + table + "')")) {
            while (result.next()) {
                if (column.equalsIgnoreCase(result.getString("name"))) {
                    return true;
                }
            }
            return false;
        }
    }

    private long count(Connection connection, String table) throws Exception {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM \"" + table + "\"")) {
            return result.next() ? result.getLong(1) : 0;
        }
    }
}
