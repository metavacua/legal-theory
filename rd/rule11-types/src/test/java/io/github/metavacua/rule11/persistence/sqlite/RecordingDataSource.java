package io.github.metavacua.rule11.persistence.sqlite;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.sqlite.SQLiteDataSource;

/**
 * A data source for a SQLite file that records, in order, what is done to every connection, statement and result set that it hands out: the transactions that
 * begin, commit and roll back, the SQL that is prepared, and what is closed. It uses the JDK's own dynamic proxies for {@code java.sql}. It shows what no
 * result of an operation can show, because SQLite ends a transaction and finalises its statements on its own when a connection is closed: that the adapter ends
 * every transaction itself, and closes everything it opens.
 */
final class RecordingDataSource extends SQLiteDataSource {

  private final List<String> events = new ArrayList<>();
  private final Set<String> open = new LinkedHashSet<>();
  private final boolean beginsTransactions;
  private int counter;

  /**
   * @param beginsTransactions whether every connection that it hands out is already in a transaction (its auto-commit is off), as a data source of a pool
   *                           can give it
   */
  RecordingDataSource(String url, boolean beginsTransactions) {
    this.beginsTransactions = beginsTransactions;
    setUrl(url);
  }

  @Override
  public Connection getConnection() throws SQLException {
    Connection connection = recorded(super.getConnection(), Connection.class);
    if (beginsTransactions) connection.setAutoCommit(false);
    return connection;
  }

  /** What was done, in order: {@code open Connection#1}, {@code setAutoCommit(false)}, {@code prepare SELECT ...}, {@code commit}, {@code close Connection#1}, ... */
  synchronized List<String> events() {
    return List.copyOf(events);
  }

  /** The connections, statements and result sets that were opened and are not closed. */
  synchronized Set<String> stillOpen() {
    return Set.copyOf(open);
  }

  private synchronized String opened(Class<?> type) {
    String name = type.getSimpleName() + "#" + (++counter);
    events.add("open " + name);
    open.add(name);
    return name;
  }

  private synchronized void happened(String event) {
    events.add(event);
  }

  private synchronized void closed(String name) {
    events.add("close " + name);
    open.remove(name);
  }

  private <T> T recorded(T target, Class<T> type) {
    String name = opened(type);
    return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (proxy, method, args) -> {
      Object result;
      try {
        result = method.invoke(target, args);
      } catch (InvocationTargetException e) {
        throw e.getCause();
      }
      switch (method.getName()) {
        case "close" -> closed(name);
        case "setAutoCommit" -> happened("setAutoCommit(" + args[0] + ")");
        case "commit", "rollback", "executeUpdate" -> happened(method.getName());
        case "execute" -> happened("execute" + (args == null ? "" : " " + args[0]));
        case "prepareStatement" -> {
          happened("prepare " + args[0]);
          return recorded((PreparedStatement) result, PreparedStatement.class);
        }
        case "createStatement" -> {
          return recorded((Statement) result, Statement.class);
        }
        case "executeQuery", "getGeneratedKeys" -> {
          return recorded((ResultSet) result, ResultSet.class);
        }
        default -> { }
      }
      return result;
    }));
  }
}
