package ca.vinaitsolution.telesoin.application.sante;

import ca.vinaitsolution.telesoin.application.exercice.ReglesDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.ChampsDExercice;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;

/**
 * Les volets du dossier de santé que la personne peut écrire (Devis 4.1, US-452) : l'écran ne propose que
 * ceux-là. Un volet est permis quand la personne détient la permission de l'écrire <em>et</em> qu'un de ses
 * champs d'exercice ouvre la règle de l'établissement; sans règle, la permission seule décide.
 *
 * <p>Aucune permission n'est exigée pour poser la question : la réponse ne dit rien d'un usager, seulement
 * ce que la personne elle-même peut faire, et chaque écriture reste vérifiée au serveur.
 */
public class ConsulterLesVoletsPermis {

    static final String CONSIGNER = "dossier-sante.dossier.consigner";
    static final String CONSIGNER_UNE_ALLERGIE = "dossier-sante.allergies.consigner";

    private final ReglesDeConsignation regles;

    public ConsulterLesVoletsPermis(ReglesDeConsignation regles) {
        this.regles = regles;
    }

    /** Pour chaque volet : la personne peut-elle l'écrire? */
    public record VoletsPermis(boolean problemes, boolean allergies, boolean medication, boolean consultations) {
    }

    public VoletsPermis executer(ContexteAutorisation contexte) {
        ChampsDExercice champs = regles.champsDe(contexte);
        boolean consigne = contexte.possedePermission(CONSIGNER, Role.ROLE_TS_INTERVENANT);
        boolean recueilleLesAllergies = contexte.possedePermission(CONSIGNER_UNE_ALLERGIE, Role.ROLE_TS_INTERVENANT,
                Role.ROLE_TS_INSCRIPTION);
        return new VoletsPermis(
                consigne && ouvert(contexte, champs, NatureDeConsignation.PROBLEME_DE_SANTE),
                recueilleLesAllergies && ouvert(contexte, champs, NatureDeConsignation.ALLERGIE),
                consigne && ouvert(contexte, champs, NatureDeConsignation.MEDICATION),
                consigne && ouvert(contexte, champs, NatureDeConsignation.CONSULTATION));
    }

    private boolean ouvert(ContexteAutorisation contexte, ChampsDExercice champs, NatureDeConsignation nature) {
        return regles.regle(contexte.etablissement(), nature, NatureDeConsignation.REFERENCE_DU_VOLET)
                .estOuverteA(champs);
    }
}
