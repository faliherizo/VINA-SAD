package ca.vinaitsolution.telesoin.infrastructure.cloisonnement;

import ca.vinaitsolution.telesoin.infrastructure.sgbd.Sgbd;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * Port : pose la portée de la base dans la session d'une connexion, là où la lisent les politiques du SGBD — RLS de
 * PostgreSQL (Liquibase 130, ADR-0090), Security Policy de SQL Server (Liquibase 270, ADR-0223).
 *
 * <p>Calqué sur {@code ca.vinaitsolution.vhp.persistance.api.ContexteSession} de {@code vhp-socle}. Une implantation
 * par SGBD, choisie par la configuration ({@link CatalogueDesContextesDeSession}); toutes passent le même contrat
 * d'isolation sur leur SGBD réel.
 */
public interface ContexteSession {

    /** SGBD dont cette implantation parle la langue de session. */
    Sgbd sgbd();

    /**
     * Pose cette portée sur la connexion, en remplaçant toute portée précédente : une connexion revenue du pool ne
     * transmet rien de son emprunt passé.
     */
    void ouvrir(Connection connexion, PorteeDeLaBase portee) throws SQLException;
}
