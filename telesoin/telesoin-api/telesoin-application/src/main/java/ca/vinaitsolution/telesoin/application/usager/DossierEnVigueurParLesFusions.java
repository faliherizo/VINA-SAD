package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.identite.DossiersEnVigueur;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.Optional;
import java.util.UUID;

/**
 * Le dossier en vigueur d'un usager, lu au réseau des fusions de son établissement (US-647, ADR-0243) : le dernier
 * dossier conservé de la chaîne. Lu sous le contexte système de l'établissement du compte, qui ne porte aucun rôle :
 * il ne lit que les doublons, jamais un dossier.
 */
public class DossierEnVigueurParLesFusions implements DossiersEnVigueur {

    private final LectureDuReseauDesFusions reseau;

    public DossierEnVigueurParLesFusions(LectureDuReseauDesFusions reseau) {
        this.reseau = reseau;
    }

    @Override
    public String enVigueur(IdentifiantEtablissement etablissement, String dossier) {
        return dossierDe(dossier).map(lu -> reseau.autourDe(ContexteAutorisation.systeme(etablissement), lu)
                .conserveDe(lu).toString()).orElse(dossier);
    }

    /** Une identité métier qui n'est pas un UUID ne désigne aucun dossier : rien à résoudre. */
    private static Optional<IdentifiantUsager> dossierDe(String identite) {
        if (identite == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(new IdentifiantUsager(UUID.fromString(identite)));
        } catch (IllegalArgumentException pasUnDossier) {
            return Optional.empty();
        }
    }
}
