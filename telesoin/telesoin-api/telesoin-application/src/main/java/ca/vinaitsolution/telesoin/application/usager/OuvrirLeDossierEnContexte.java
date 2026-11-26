package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;

/**
 * L'appel contextuel depuis le DCI (critère 19.10, ADR-0066) : le DCI ouvre la plateforme sur l'usager qu'il affiche,
 * désigné par son NAM, et la personne arrive à son dossier sans se réauthentifier — la session vient de la fédération
 * d'identité qu'elle partage avec le DCI (ADR-0025). Le contexte ne donne aucun droit : la permission et la portée sont
 * celles de la personne, et l'ouverture est journalisée comme une consultation du registre.
 */
public class OuvrirLeDossierEnContexte {

    private final DepotUsagers usagers;

    public OuvrirLeDossierEnContexte(DepotUsagers usagers) {
        this.usagers = usagers;
    }

    /** L'identifiant du dossier de l'usager que désigne ce NAM dans l'établissement. */
    @Journalise(ActeJournalise.CONSULTER_LE_REGISTRE_DES_USAGERS)
    public String ouvrir(ContexteAutorisation contexte, String nam) {
        contexte.exigerPermission("usager.usagers.consulter", Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_INTERVENANT,
                Role.ROLE_TS_PILOTAGE);
        return usagers.parNam(contexte, new NumeroAssuranceMaladie(nam))
                .map(usager -> usager.identifiant().valeur().toString())
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.usager.aucun-dossier-etablissement-nam",
                        "Aucun dossier de l'établissement pour ce NAM."));
    }
}
