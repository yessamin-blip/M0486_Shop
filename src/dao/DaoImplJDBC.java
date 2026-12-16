package dao;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;

import model.Amount;
import model.Employee;
import model.Product;

public class DaoImplJDBC implements Dao {
	Connection connection;

	// initial employees inserted by seedEmployee()
	private static final Employee[] SEED_EMPLOYEES = {
			new Employee(123, "Test", "test")
	};

	@Override
	public void connect() {
		// Define connection parameters
		String url = "jdbc:mysql://localhost:3306/shop?createDatabaseIfNotExist=true";
		String user = "root";
		String pass = "";
		try {
			this.connection = DriverManager.getConnection(url, user, pass);
		} catch (SQLException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}

	}

	@Override
	public void disconnect() {
		// TODO Auto-generated method stub
		if (connection != null) {
			try {
				connection.close();
			} catch (SQLException e) {
				// TODO Auto-generated catch block
				e.printStackTrace();
			}
		}
		
	}

	@Override
	public Employee getEmployee(int employeeId, String password) {
		Employee employee = null;
		String query = "select * from employee where employeeId= ? and password = ? ";
		// no connection, login fails instead of NullPointerException
		if (connection == null) {
			return null;
		}
		
		try (PreparedStatement ps = connection.prepareStatement(query)) { 
    		ps.setInt(1,employeeId);
    	  	ps.setString(2,password);
    	  	//System.out.println(ps.toString());
            try (ResultSet rs = ps.executeQuery()) {
            	if (rs.next()) {
            		employee = new Employee(rs.getInt(1), rs.getString(2), rs.getString(3));
            	}
            }
        } catch (SQLException e) {
			// in case error in SQL
			e.printStackTrace();
		}
    	return employee;
	}

	@Override
	public ArrayList<Product> getInventory() {

		ArrayList<Product> inventory = new ArrayList<Product>();

		// leo todos los productos de la tabla inventory
		String query = "select id, name, wholesalerPrice, available, stock from inventory";

		// si no hay conexion devuelvo la lista vacia
		if (connection == null) {
			return inventory;
		}

		try (Statement st = connection.createStatement();
				ResultSet rs = st.executeQuery(query)) {

			// recorro cada fila de la tabla
			while (rs.next()) {

				// creo el producto con los datos de la fila
				Product product = new Product(rs.getString("name"), new Amount(rs.getDouble("wholesalerPrice")),
						rs.getBoolean("available"), rs.getInt("stock"));

				// le pongo el id de la tabla para luego poder actualizarlo o borrarlo
				product.setId(rs.getInt("id"));

				inventory.add(product);
			}

		} catch (SQLException e) {

			// si falla la consulta muestro el error
			e.printStackTrace();
		}

		return inventory;
	}

	@Override
	public boolean writeInventory(ArrayList<Product> inventory) {

		// antes esto no hacia nada porque el inventario se exportaba a un fichero,
		// ahora cada producto se inserta en la tabla historical_inventory,
		// por eso cada vez que exporto se guarda una foto nueva del inventario con su fecha

		String query = "insert into historical_inventory (id_product, name, wholesalerPrice, available, stock, created_at) values (?, ?, ?, ?, ?, ?)";

		// si no hay conexion no puedo guardar nada
		if (connection == null) {
			return false;
		}

		// la misma fecha para todos los productos de esta exportacion
		Timestamp now = new Timestamp(System.currentTimeMillis());

		try (PreparedStatement ps = connection.prepareStatement(query)) {

			// recorro el inventario y meto una fila por producto
			for (Product product : inventory) {

				ps.setInt(1, product.getId());
				ps.setString(2, product.getName());
				ps.setDouble(3, product.getWholesalerPrice().getValue());
				ps.setBoolean(4, product.isAvailable());
				ps.setInt(5, product.getStock());
				ps.setTimestamp(6, now);

				ps.executeUpdate();
			}

			return true;

		} catch (SQLException e) {

			// si falla el insert devuelvo false para que salga el mensaje de error
			e.printStackTrace();
			return false;
		}
	}

	@Override
	public void addProduct(Product product) {

		// antes el producto nuevo solo se guardaba en la lista del inventario,
		// ahora tambien se inserta en la tabla inventory,
		// por eso cuando vuelva a abrir la tienda el producto sigue ahi

		String query = "insert into inventory (name, wholesalerPrice, available, stock) values (?, ?, ?, ?)";

		// si no hay conexion no puedo insertar nada
		if (connection == null) {
			return;
		}

		try (PreparedStatement ps = connection.prepareStatement(query, Statement.RETURN_GENERATED_KEYS)) {

			ps.setString(1, product.getName());
			ps.setDouble(2, product.getWholesalerPrice().getValue());
			ps.setBoolean(3, product.isAvailable());
			ps.setInt(4, product.getStock());

			ps.executeUpdate();

			// el id lo pone la tabla (auto_increment), asi que se lo copio al producto
			// para que luego el update y el delete usen el id bueno
			try (ResultSet rs = ps.getGeneratedKeys()) {
				if (rs.next()) {
					product.setId(rs.getInt(1));
				}
			}

		} catch (SQLException e) {

			// si falla el insert muestro el error
			e.printStackTrace();
		}
	}

	@Override
	public void updateProduct(Product product) {

		// antes el cambio solo se hacia en la lista del inventario,
		// ahora tambien se actualiza la fila de la tabla inventory con el id del producto,
		// por eso cuando vuelva a abrir la tienda el stock nuevo sigue ahi

		String query = "update inventory set name = ?, wholesalerPrice = ?, available = ?, stock = ? where id = ?";

		// si no hay conexion no puedo actualizar nada
		if (connection == null) {
			return;
		}

		try (PreparedStatement ps = connection.prepareStatement(query)) {

			ps.setString(1, product.getName());
			ps.setDouble(2, product.getWholesalerPrice().getValue());
			ps.setBoolean(3, product.isAvailable());
			ps.setInt(4, product.getStock());
			ps.setInt(5, product.getId());

			ps.executeUpdate();

		} catch (SQLException e) {

			// si falla el update muestro el error
			e.printStackTrace();
		}
	}

	@Override
	public void deleteProduct(int id) {

		// antes el producto solo se quitaba de la lista del inventario,
		// ahora tambien se borra de la tabla inventory usando su id,
		// por eso cuando vuelva a abrir la tienda el producto ya no sale

		String query = "delete from inventory where id = ?";

		// si no hay conexion no puedo borrar nada
		if (connection == null) {
			return;
		}

		try (PreparedStatement ps = connection.prepareStatement(query)) {

			ps.setInt(1, id);
			ps.executeUpdate();

		} catch (SQLException e) {

			// si falla el delete muestro el error
			e.printStackTrace();
		}
	}

	@Override
	public ArrayList<Employee> getEmployees() throws SQLException {
		checkConnection();
		ArrayList<Employee> employees = new ArrayList<>();
		String query = "select employeeId, name, password from employee order by employeeId";

		try (Statement st = connection.createStatement();
				ResultSet rs = st.executeQuery(query)) {
			while (rs.next()) {
				employees.add(new Employee(rs.getInt("employeeId"), rs.getString("name"), rs.getString("password")));
			}
		}
		return employees;
	}

	@Override
	public Employee getEmployeeById(int employeeId) throws SQLException {
		checkConnection();
		Employee employee = null;
		String query = "select employeeId, name, password from employee where employeeId = ?";

		try (PreparedStatement ps = connection.prepareStatement(query)) {
			ps.setInt(1, employeeId);
			try (ResultSet rs = ps.executeQuery()) {
				if (rs.next()) {
					employee = new Employee(rs.getInt("employeeId"), rs.getString("name"), rs.getString("password"));
				}
			}
		}
		return employee;
	}

	@Override
	public void addEmployee(Employee employee) throws SQLException {
		checkConnection();
		String query = "insert into employee (employeeId, name, password) values (?, ?, ?)";

		try (PreparedStatement ps = connection.prepareStatement(query)) {
			ps.setInt(1, employee.getEmployeeId());
			ps.setString(2, employee.getName());
			ps.setString(3, employee.getPassword());
			ps.executeUpdate();
		}
	}

	@Override
	public void updateEmployee(Employee employee) throws SQLException {
		checkConnection();
		String query = "update employee set name = ?, password = ? where employeeId = ?";

		try (PreparedStatement ps = connection.prepareStatement(query)) {
			ps.setString(1, employee.getName());
			ps.setString(2, employee.getPassword());
			ps.setInt(3, employee.getEmployeeId());
			if (ps.executeUpdate() == 0) {
				throw new SQLException("No existe el empleado " + employee.getEmployeeId());
			}
		}
	}

	@Override
	public void deleteEmployee(int employeeId) throws SQLException {
		checkConnection();
		String query = "delete from employee where employeeId = ?";

		try (PreparedStatement ps = connection.prepareStatement(query)) {
			ps.setInt(1, employeeId);
			if (ps.executeUpdate() == 0) {
				throw new SQLException("No existe el empleado " + employeeId);
			}
		}
	}

	/**
	 * connect() only prints the error, so fail here with a clear message
	 */
	private void checkConnection() throws SQLException {
		if (connection == null || connection.isClosed()) {
			throw new SQLException("No hay conexión con la base de datos");
		}
	}

	@Override
	public ArrayList<Employee> seedEmployee() throws SQLException {
		checkConnection();
		ArrayList<Employee> created = new ArrayList<>();
		String createTable = "create table if not exists employee ("
				+ "employeeId int not null primary key, "
				+ "name varchar(100) not null, "
				+ "password varchar(100) not null)";
		String insert = "insert ignore into employee (employeeId, name, password) values (?, ?, ?)";

		try (Statement st = connection.createStatement()) {
			st.executeUpdate(createTable);
		}
		try (PreparedStatement ps = connection.prepareStatement(insert)) {
			for (Employee employee : SEED_EMPLOYEES) {
				ps.setInt(1, employee.getEmployeeId());
				ps.setString(2, employee.getName());
				ps.setString(3, employee.getPassword());
				// 0 rows means employee already existed
				if (ps.executeUpdate() == 1) {
					created.add(getEmployeeById(employee.getEmployeeId()));
				}
			}
		}
		return created;
	}

}
