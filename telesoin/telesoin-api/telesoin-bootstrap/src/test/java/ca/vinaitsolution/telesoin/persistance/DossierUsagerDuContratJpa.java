package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

/**
 * Ce dont les contrats du lot h-3 (dossier usager, fiche et signature électronique; US-609-h3, ADR-0229) ont besoin
 * autour des dépôts essayés, en plus des usagers de la documentation clinique : des usagers nommés et datés pour la
 * recherche, et des valeurs de référentiel neuves. Tout s'écrit comme une migration, par le fil de l'essai.
 */
public interface DossierUsagerDuContratJpa extends DocumentationCliniqueDuContratJpa {

    /** Un usager inscrit au registre de cet établissement, avec son nom, son prénom, sa naissance et son NAM. */
    default IdentifiantUsager usagerNomme(IdentifiantEtablissement ici, String prenom, String nom, LocalDate naissance,
                                          String nam) {
        UUID usager = UUID.randomUUID();
        jdbcDeLApplication().update("insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance, "
                        + "source, creee_a, creee_par) values (?, ?, ?, ?, ?, ?, 'SAISIE_MANUELLE', ?, 'essai.contrat')",
                dialecte().versBase(usager), ici.code(), nam, nom, prenom, naissance,
                LocalDateTime.ofInstant(MAINTENANT, ZoneOffset.UTC));
        return new IdentifiantUsager(usager);
    }

    /** Un NAM que nul autre usager du contrat ne porte. */
    static String namNeuf() {
        return "TS" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    }

    /** Une valeur neuve de ce référentiel de cet établissement. */
    default IdentifiantValeur valeur(IdentifiantEtablissement ici, String type) {
        return valeurDeReferentiel(ici, type, null);
    }
}
