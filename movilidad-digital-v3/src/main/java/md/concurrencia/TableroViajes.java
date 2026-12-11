package md.concurrencia;

import java.util.Iterator;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;
import md.modelo.Servicio;
import md.modelo.Vehiculo;
import md.modelo.Viaje;

public class TableroViajes {

    private final int capacidadMaxima;
    private final List<Viaje> viajesPendientes = new LinkedList<>();
    private final ReentrantLock lockTablero = new ReentrantLock(true);
    private final Condition hayEspacio = lockTablero.newCondition();
    private final Condition hayViajesOFin = lockTablero.newCondition();

    private boolean emisionFinalizada = false;

    public TableroViajes(int capacidadMaxima) {
        this.capacidadMaxima = Math.max(1, capacidadMaxima);
    }

    public void publicarViaje(Viaje viaje) throws InterruptedException {
        if (viaje == null) {
            return;
        }
        lockTablero.lock();
        try {
            while (viajesPendientes.size() >= capacidadMaxima && !emisionFinalizada) {
                hayEspacio.await();
            }
            if (emisionFinalizada) {
                return;
            }
            viajesPendientes.addLast(viaje);

            String idCorto = viaje.getId().toString().substring(0, 8);
            String cliente = viaje.getCliente() != null ? viaje.getCliente().getNombre() : "Desconocido";
            String servicio = viaje.getServicio() != null
                    ? viaje.getServicio().getNombre() + " (" + viaje.getServicio().getTipoServicio() + ")"
                    : "N/D";
            String origen = viaje.getOrigen() != null ? viaje.getOrigen().getDireccion() : "Origen";
            String destino = viaje.getDestino() != null ? viaje.getDestino().getDireccion() : "Destino";
            String costo = String.format("%.2f", viaje.getCostoCalculado());

            System.out.println("[Tablero] Nueva solicitud #" + idCorto
                    + " | Cliente: " + cliente
                    + " | Servicio: " + servicio
                    + " | Origen: " + origen
                    + " -> Destino: " + destino
                    + " | Tarifa est.: $" + costo);

            hayViajesOFin.signalAll();
        } finally {
            lockTablero.unlock();
        }
    }

    /**
     * Busca y extrae en orden FIFO el primer viaje compatible con el vehículo del conductor.
     * Si no hay ninguno compatible disponible, espera sin consumir CPU hasta que haya cambios o cierre.
     */
    public Viaje tomarViajeCompatible(Vehiculo vehiculo) throws InterruptedException {
        if (vehiculo == null) {
            return null;
        }
        lockTablero.lock();
        try {
            while (true) {
                Iterator<Viaje> it = viajesPendientes.iterator();
                while (it.hasNext()) {
                    Viaje candidato = it.next();
                    if (esCompatible(vehiculo, candidato)) {
                        it.remove();
                        hayEspacio.signalAll();
                        return candidato;
                    }
                }

                if (emisionFinalizada && viajesPendientes.isEmpty()) {
                    return null;
                }

                if (emisionFinalizada) {
                    // Espera acotada si quedan viajes sin match tras finalizar la emisión
                    hayViajesOFin.await(250, TimeUnit.MILLISECONDS);
                    if (emisionFinalizada && !tieneViajeCompatible(vehiculo)) {
                        return null;
                    }
                } else {
                    hayViajesOFin.await();
                }
            }
        } finally {
            lockTablero.unlock();
        }
    }

    private boolean tieneViajeCompatible(Vehiculo vehiculo) {
        for (Viaje v : viajesPendientes) {
            if (esCompatible(vehiculo, v)) {
                return true;
            }
        }
        return false;
    }

    public static boolean esCompatible(Vehiculo vehiculo, Viaje viaje) {
        if (vehiculo == null || viaje == null || viaje.getServicio() == null) {
            return false;
        }
        Servicio serv = viaje.getServicio();
        return vehiculo.getTipoVehiculo() == serv.getTipoVehiculo()
                && vehiculo.getCategoriaVehiculo() == serv.getCategoriaVehiculo()
                && vehiculo.getTiposServicios().contains(serv.getTipoServicio());
    }

    public void marcarFinEmision() {
        lockTablero.lock();
        try {
            this.emisionFinalizada = true;
            hayViajesOFin.signalAll();
            hayEspacio.signalAll();
        } finally {
            lockTablero.unlock();
        }
    }

    public int getCantidadPendientes() {
        lockTablero.lock();
        try {
            return viajesPendientes.size();
        } finally {
            lockTablero.unlock();
        }
    }

    public List<Viaje> drenarPendientesRestantes() {
        lockTablero.lock();
        try {
            List<Viaje> restantes = new ArrayList<>(viajesPendientes);
            viajesPendientes.clear();
            hayEspacio.signalAll();
            return restantes;
        } finally {
            lockTablero.unlock();
        }
    }

    public void adquirirLock() {
        lockTablero.lock();
    }

    public void liberarLock() {
        lockTablero.unlock();
    }
}