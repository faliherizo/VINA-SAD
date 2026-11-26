package ca.vinaitsolution.telesoin.domain.demarrage;

import java.util.function.Supplier;

/**
 * Port d'écriture en une seule transaction (critère 19.13, ADR-0128) : les fiches, les suivis et le rapport d'un import
 * s'écrivent ensemble ou pas du tout. Un import interrompu ne laisse ainsi aucune fiche sans son rapport; et comme le
 * contrôle est idempotent, le rejouer suffit.
 */
public interface EcritureAtomique {

    <T> T executer(Supplier<T> travail);
}
