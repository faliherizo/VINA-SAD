package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.UUID;

/**
 * Port : où les paquets d'archive sont rangés (ADR-0092). Son adaptateur les dépose à l'entrepôt de documents de
 * l'usager (ADR-0061), chiffrés au repos par la clé de l'établissement (ADR-0060) : la destruction de l'usager les
 * emporte avec ses autres contenus.
 */
public interface EntrepotDesArchives {

    void deposer(IdentifiantEtablissement etablissement, UUID usager, UUID paquet, byte[] octets);

    /** Les octets du paquet tels qu'ils ont été déposés; {@code RessourceIntrouvable} s'il n'existe pas. */
    byte[] lire(IdentifiantEtablissement etablissement, UUID usager, UUID paquet);
}
