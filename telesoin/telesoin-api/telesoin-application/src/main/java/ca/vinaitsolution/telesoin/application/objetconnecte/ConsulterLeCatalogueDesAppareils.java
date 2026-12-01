package ca.vinaitsolution.telesoin.application.objetconnecte;

import ca.vinaitsolution.telesoin.domain.objetconnecte.CatalogueDesModeles;
import ca.vinaitsolution.telesoin.domain.objetconnecte.ModeleAppareil;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.List;

/**
 * Catalogue des modèles d'appareils, contrat d'intégration, simulation et banc d'essai (section 9).
 *
 * <p>Aucune de ces lectures ne touche à un dossier : elles décrivent des produits ou éprouvent un
 * décodeur. Elles décidaient pourtant à la porte du transport, par rôle codé, faute de cas
 * d'utilisation qui vérifie quoi que ce soit — si bien qu'un rôle personnalisé ne pouvait pas ouvrir
 * l'inventaire du parc, qui lit ce catalogue. La permission décide désormais ici (DYN-09), pour
 * exactement les rôles que la porte admettait, l'administration comprise : elle éprouve un appareil
 * sans qu'aucune donnée de santé lui soit ouverte.
 */
public class ConsulterLeCatalogueDesAppareils {

    /** Les modèles du catalogue, ou ceux qui fonctionnent sans téléphone ni Internet au domicile. */
    public List<ModeleAppareil> modeles(ContexteAutorisation contexte, boolean sansTelephone) {
        exigerLaConsultation(contexte);
        return sansTelephone ? CatalogueDesModeles.sansTelephoneNiInternet() : CatalogueDesModeles.tous();
    }

    public ModeleAppareil modele(ContexteAutorisation contexte, String code) {
        exigerLaConsultation(contexte);
        return CatalogueDesModeles.parCode(code)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.objetconnecte.modele-inconnu",
                        "Modèle inconnu : {{code}}",
                        ParametreDeRefus.texte("code", String.valueOf(code))));
    }

    /**
     * Pour le contrat d'intégration et le banc d'essai, qui lisent le catalogue sans en rendre une fiche.
     *
     * <p>La console d'essai a sa propre permission (DYN-09), qui ouvre aussi ces lectures : elle ne
     * fait rien d'autre que choisir un modèle du catalogue et l'éprouver. Sans cela, un rôle
     * personnalisé à qui l'on confie la console la verrait s'ouvrir sur un refus.
     */
    public void exigerLaConsultation(ContexteAutorisation contexte) {
        if (contexte.possedePermission("objets-connectes.console.utiliser", Role.ROLE_TS_PARC,
                Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION)) {
            return;
        }
        contexte.exigerPermission("objets-connectes.catalogue.consulter", Role.ROLE_TS_PARC,
                Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INSCRIPTION,
                Role.ROLE_TS_ADMINISTRATION);
    }
}
