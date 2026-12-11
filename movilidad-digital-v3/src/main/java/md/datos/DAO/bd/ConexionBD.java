package md.datos.DAO.bd;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class ConexionBD {
	
	private static final String URL_DEFECTO = "jdbc:postgresql://pgs.fi.mdn.unp.edu.ar:30000/bd1";
    private static final String USER_DEFECTO = "estudiante";
    private static final String PASS_DEFECTO = "bd1estudiante";
    private final String url;
    private final String user;
    private final String password;
    
    /* Se utilizan dos constructores porque se separa cómo se obtiene la configuración de cómo se inicializa el objeto:
     * ConexionBD() sabe buscar configuración en el entorno. 
     * ConexionBD(url, user, password) sabe inicializar una conexión con datos explícitos.
   
     * ConexionBD() resuelve las credenciales por orden de precedencia aplicando la cadena de prioridades/fallback:
     * propiedad JVM -> variable de entorno -> constante por defecto
     * Luego delega la inicialización del objeto al constructor principal mediante this(...)
    */
    public ConexionBD() {
    	this(
    		System.getProperty("db.url", System.getenv().getOrDefault("DB_URL", URL_DEFECTO)),
            System.getProperty("db.user", System.getenv().getOrDefault("DB_USER", USER_DEFECTO)),
            System.getProperty("db.password", System.getenv().getOrDefault("DB_PASSWORD", PASS_DEFECTO))
        );
    }

    // Recibe valores ya determinados y sabe construir/validar el estado interno de la instancia
    // Este constructor lo usa DAOLoader, cuando se carga explícitamente org.postgresql.Driver en conectar()
    public ConexionBD(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    // Método único para obtener la conexión activa
    public Connection conectar() {
        try {
            // Forzamos la carga explícita del driver para que Java lo reconozca
            Class.forName("org.postgresql.Driver");
            
            // Usamos 'user' (que es el nombre correcto del atributo)
            return DriverManager.getConnection(url, user, password);
        } catch (ClassNotFoundException e) {
            throw new RuntimeException("Error: No se encontró el driver JDBC de PostgreSQL en el classpath.", e);
        } catch (SQLException e) {
            throw new RuntimeException("Error al conectar con la base de datos de la facultad.", e);
        }
    }

    public String getUrl() {
        return url;
    }

    public String getUser() {
        return user;
    }
}