package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeDAccesAuDossier;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.UsagerInscrit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Portée d'équipe d'essai pour les lectures : refuse, comme {@code PorteeDuDossier}, les usagers qu'aucune équipe de la
 * personne ne suit — ici, ceux que l'essai déclare hors de sa portée — et retient chaque permission vérifiée. Les
 * écritures ne sont pas l'objet de ces essais.
 */
public final class PorteeHorsEquipeDEssai implements PorteeDAccesAuDossier {

    public final Set<IdentifiantUsager> horsDeLaPortee = new HashSet<>();
    public final List<String> permissionsVerifiees = new ArrayList<>();

    @Override
    public void exigerLAcces(ContexteAutorisation contexte, IdentifiantUsager usager, AccesAuDossier.Action action) {
        exiger(contexte, action.permission(), usager);
    }

    @Override
    public void exiger(ContexteAutorisation contexte, String permission, IdentifiantUsager usager) {
        permissionsVerifiees.add(permission);
        if (horsDeLaPortee.contains(usager)) {
            throw new AccesRefuse("refus.application.organisation.usager-releve-equipe-dont-vous-etes-membre",
                    "Cet usager relève d'une équipe dont vous n'êtes pas membre : votre rôle "
                    + "limite cette lecture aux usagers de vos équipes.");
        }
    }

    @Override
    public UsagerInscrit exigerLEcriture(ContexteAutorisation contexte, String permission, IdentifiantUsager usager) {
        throw new UnsupportedOperationException("Les écritures ne sont pas l'objet de cette portée d'essai.");
    }
}
