package com.globaports.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** DTOs de solo lectura: dashboard, caja, reportes y auditoría. */
public final class ConsultasDTO {
    private ConsultasDTO() {
    }

    public record EstadoConteo(String estado, long cantidad) {
    }

    public record Dashboard(List<EstadoConteo> porEstado, long atrasados, BigDecimal porCobrar, BigDecimal ventasMes,
                            BigDecimal recaudadoHoy, BigDecimal recaudadoMes) {
    }

    public record PagoCaja(Long pagoId, String codigoRecibo, LocalDateTime fechaHora, String pedidoId, String cliente,
                           String tipoPago, String metodoPago, BigDecimal monto, String referencia, String cobradoPor,
                           String estadoRecibo) {
    }

    public record TotalMetodo(String metodo, BigDecimal total) {
    }

    public record Caja(List<TotalMetodo> totalesPorMetodo, BigDecimal totalNeto, List<PagoCaja> pagos) {
    }

    public record PorCobrar(String idPedido, String cliente, String celular, String estadoActual,
                            LocalDate fechaEntregaComprometida, BigDecimal total, BigDecimal pagado, BigDecimal saldo) {
    }

    public record ReportePedido(String idPedido, String tipoDocumento, LocalDateTime fechaIngreso,
                                LocalDate fechaEntregaComprometida, LocalDateTime fechaEntregaReal,
                                String indicadorCumplimiento, String estadoActual, String prioridad, String cliente,
                                String vendedor, boolean conFactura, long totalUnidades, BigDecimal totalMedida,
                                BigDecimal totalPedido, BigDecimal costoEstimado, BigDecimal margenBruto,
                                BigDecimal totalPagado, BigDecimal saldoPendiente, String estadoPago) {
    }

    public record ResumenUsuario(String usuario, String rol, long acciones) {
    }

    public record ResumenEstado(String estado, long cambios, Double horasPromedio) {
    }

    public record ResumenBitacora(long totalCambios, long pedidosInvolucrados, long reprocesos, long anulaciones,
                                  List<ResumenUsuario> porUsuario, List<ResumenEstado> porEstado) {
    }

    public record BitacoraFila(String codigoBitacora, LocalDateTime fechaHora, String pedidoId, String estadoAnterior,
                               String estadoNuevo, String usuario, String rol, String observaciones) {
    }
}
