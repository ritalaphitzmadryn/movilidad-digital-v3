package md.ui.impl.javafx.controller;

import java.net.URL;
import java.util.List;
import java.util.ResourceBundle;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.stage.Stage;
import md.datos.DAO.bd.ConexionBD;
import md.datos.DAO.bd.ServicioDaoBd;
import md.datos.DAO.bd.HistorialViajeDaoBd;
import md.modelo.Usuario;
import md.modelo.Viaje;

public class PanelHistorialConductorController {

    @FXML
    private ListView<Viaje> listHistorialViajes;

    private String emailConductor;
    private Usuario usuarioActual;

    public void setUsuarioActual(Usuario usuarioActual) {
        this.usuarioActual = usuarioActual;
    }

    /**
     * Recibe el email del conductor logueado actualmente y carga su historial
     */
    public void initData(String emailConductor) {
        this.emailConductor = emailConductor;
        cargarHistorial();
    }

    @FXML
    public void initialize() {
        listHistorialViajes.setCellFactory(param -> new ListCell<Viaje>() {
            @Override
            protected void updateItem(Viaje viaje, boolean empty) {
                super.updateItem(viaje, empty);
                if (empty || viaje == null) {
                    setText(null);
                } else {
                    String textoCliente = "Cliente";
                    if (viaje.getCliente() != null) {
                    	String nombreCliente = viaje.getCliente().getNombre();
                        if (nombreCliente != null && !nombreCliente.isBlank()) {
                            textoCliente = nombreCliente;
                        } else {
                            String str = viaje.getCliente().toString();
                            if (str != null && !str.isBlank() && !str.contains("@")) {
                                textoCliente = str;
                            }
                        }
                    }

                    double km = 0.0;
                    if (viaje.getOrigen() != null && viaje.getDestino() != null) {
                        km = viaje.getOrigen().calcularDistancia(viaje.getDestino());
                    }

                    String origenTexto = (viaje.getOrigen() != null && viaje.getOrigen().getDireccion() != null)
                            ? viaje.getOrigen().getDireccion()
                            : "";
                    String destinoTexto = (viaje.getDestino() != null && viaje.getDestino().getDireccion() != null)
                            ? viaje.getDestino().getDireccion()
                            : "";

                    String rutaTexto;
                    if (!origenTexto.isBlank() && !destinoTexto.isBlank()) {
                        rutaTexto = origenTexto + " ➔ " + destinoTexto;
                    } else if (!origenTexto.isBlank()) {
                        rutaTexto = origenTexto;
                    } else {
                        rutaTexto = destinoTexto;
                    }

                    setText(String.format(
                            "👤 %s\n📍 Ruta: %s\n📏 Distancia: %.2f km  |  💰 Costo: $%.2f [%s]",
                            textoCliente,
                            rutaTexto,
                            km,
                            viaje.getCostoCalculado(),
                            viaje.getEstadoActual()
                    ));
                }
            }
        });
    }

    private void cargarHistorial() {
        if (emailConductor == null || emailConductor.isBlank()) {
            listHistorialViajes.setItems(FXCollections.observableArrayList());
            return;
        }

        try {
            ConexionBD conexion = new ConexionBD();
            HistorialViajeDaoBd dao = new HistorialViajeDaoBd(conexion);

            List<Viaje> historial = dao.cargarHistorialPorConductor(emailConductor);

            ObservableList<Viaje> items = FXCollections.observableArrayList(historial);
            listHistorialViajes.setItems(items);
        } catch (Exception e) {
            System.err.println("Error al cargar el historial del conductor: " + e.getMessage());
            e.printStackTrace();
            listHistorialViajes.setItems(FXCollections.observableArrayList());
        }
    }

    @FXML
    private void handleVolverPanel() {
        try {
            URL url = getClass().getResource("/ui/javafx/vistas/PanelConductor.fxml");
            if (url == null) {
                System.err.println("No se encontró el FXML del panel.");
                return;
            }
            FXMLLoader loader = new FXMLLoader(url, ResourceBundle.getBundle("ui.i18n.labels"));
            Parent root = loader.load();

            PanelConductorController panelController = loader.getController();
            if (panelController != null && usuarioActual != null) {
                panelController.setUsuarioActual(usuarioActual);
            }

            Stage stage = (Stage) listHistorialViajes.getScene().getWindow();
            stage.setTitle("Movilidad Digital - Panel de Conductor");
            stage.setScene(new Scene(root));
            stage.show();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}