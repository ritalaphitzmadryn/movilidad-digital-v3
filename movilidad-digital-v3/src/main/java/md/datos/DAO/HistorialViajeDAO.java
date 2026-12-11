package md.datos.DAO;

import java.time.LocalDateTime;
import java.util.List;
import md.modelo.Viaje;

public interface HistorialViajeDAO {

	void guardarViajeRealizado(Viaje viaje, String emailConductor);
	
	List<Viaje> cargarHistorialPorConductor(String emailConductor);
	
	//Métodos útiles para auditoría
	List<Viaje> cargarTodos();
	
	List<Viaje> buscarPorRangoFechas(LocalDateTime desde, LocalDateTime hasta);
	
}
