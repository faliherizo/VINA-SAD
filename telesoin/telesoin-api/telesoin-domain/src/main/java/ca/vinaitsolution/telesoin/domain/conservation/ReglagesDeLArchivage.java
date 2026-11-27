package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/**
 * Port : les réglages d'archivage en vigueur d'un établissement (critère 3.8, ADR-0138), lus dans les paramètres de
 * son module « conservation ».
 */
@FunctionalInterface
public interface ReglagesDeLArchivage {

    ReglesDArchivage de(IdentifiantEtablissement etablissement);
}
