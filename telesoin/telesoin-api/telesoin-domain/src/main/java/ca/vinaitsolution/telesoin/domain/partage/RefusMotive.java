package ca.vinaitsolution.telesoin.domain.partage;

import java.util.Optional;

/**
 * Un refus du domaine qui peut porter son motif traduisible (critère 1.2, ADR-0123). Sans motif, il ne se
 * rédige qu'en français : c'est le cas des refus pas encore passés aux clés, que
 * {@code RefusDuDomaineArchitectureTest} compte et dont le plafond ne fait que baisser.
 */
public interface RefusMotive {

    Optional<MotifDeRefus> motif();
}
