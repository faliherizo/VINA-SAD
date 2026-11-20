package ca.vinaitsolution.telesoin.application.assistance;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.documentation.ConsulterLeModeDEmploi;
import ca.vinaitsolution.telesoin.application.plateforme.MoteursDIa;
import ca.vinaitsolution.telesoin.domain.documentation.ArticleDAide;
import ca.vinaitsolution.telesoin.domain.assistance.GuideDeLApplication;
import ca.vinaitsolution.telesoin.domain.assistance.QuestionDUsage;
import ca.vinaitsolution.telesoin.domain.assistance.ReponseDUsage;
import ca.vinaitsolution.telesoin.domain.documentation.SectionDAide;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.LieuDeTraitement;
import ca.vinaitsolution.telesoin.domain.plateforme.MoteurDIa;
import java.time.Clock;
import java.util.List;

/**
 * Guide d'usage de l'application — « comment fait-on ceci ? ».
 *
 * <p>Ce cas d'utilisation n'a <strong>aucun dépôt clinique</strong> : ni usagers, ni mesures, ni
 * consentements. Ce n'est pas une simplification, c'est la garantie. Il ne peut pas divulguer ce
 * qu'il n'a pas les moyens d'aller chercher, et cela ne dépend d'aucune vigilance à l'exécution.
 *
 * <p>D'où l'absence des deux barrières qui gardent l'assistant du domicile — titre d'accès au
 * dossier et consentement à l'aide automatisée. Elles n'auraient rien à garder ici : exiger le
 * consentement d'une personne pour expliquer à une intervenante où se règle l'horaire des rappels
 * serait un rite, non une protection, et les rites finissent par faire prendre les vraies barrières
 * pour des rites elles aussi.
 *
 * <p>La seule exigence est d'avoir une session : le mode d'emploi décrit des écrans internes, et
 * n'a pas à être lisible sans compte.
 */
public class PoserUneQuestionDUsage {

    /** Dit à la personne qui pose sa question, devant la raison que le registre donne. */
    static final String USAGE_REFUSE = "Le guide retenu par l'établissement est un modèle d'intelligence "
            + "artificielle, et il ne peut pas répondre ici";

    private final MoteursDIa<GuideDeLApplication> guides;
    private final ConsulterLeModeDEmploi modeDEmploi;
    private final Clock horloge;

    /** Un seul guide, que tout établissement emploie : ce qu'il déclare de lui-même décide de la garde. */
    public PoserUneQuestionDUsage(GuideDeLApplication guide, ConsulterLeModeDEmploi modeDEmploi,
                                  Clock horloge) {
        this(MoteursDIa.unique("guide", guide, PoserUneQuestionDUsage::decrire, null, etablissement -> horloge),
                modeDEmploi, horloge);
    }

    /** @param guides les guides offerts; chaque établissement emploie celui qu'il a retenu (ADR-0027) */
    public PoserUneQuestionDUsage(MoteursDIa<GuideDeLApplication> guides, ConsulterLeModeDEmploi modeDEmploi,
                                  Clock horloge) {
        this.guides = guides;
        this.modeDEmploi = modeDEmploi;
        this.horloge = horloge;
    }

    /** Ce que l'écran affiche : la réponse, d'où elle vient, ce qu'elle est, et qui l'a rédigée. */
    public record VueReponseDUsage(String texte, List<String> sources, String issue,
                                   String signature) {
    }

    @Journalise(ActeJournalise.POSER_UNE_QUESTION_DUSAGE)
    public VueReponseDUsage executer(ContexteAutorisation contexte, String question) {
        GuideDeLApplication guide = guides.exigerPour(contexte.etablissement(), USAGE_REFUSE);
        ReponseDUsage reponse = guide.repondre(new QuestionDUsage(question,
                metierDe(contexte), modeDEmploiDe(contexte), horloge.instant()));

        return new VueReponseDUsage(reponse.texte(), reponse.sources(), reponse.issue().name(),
                guide.signature());
    }

    /**
     * Le mode d'emploi filtré sur ce que cette personne peut réellement ouvrir.
     *
     * <p>Filtré, et non pas fourni en entier. Expliquer à une magasinière comment publier un
     * protocole lui ferait chercher un écran qu'elle n'a pas — et conclure à une panne, puisque
     * l'aide affirme qu'il existe. Un mode d'emploi qui décrit ce qu'on ne peut pas faire est pire
     * qu'un mode d'emploi incomplet.
     *
     * <p>Le mode d'emploi servi écarte déjà les modules inactifs et les écrans fermés (FONC-S10) ;
     * les parcours d'un autre métier, lisibles à l'écran, sont écartés ici en plus.
     */
    private List<SectionDAide> modeDEmploiDe(ContexteAutorisation contexte) {
        return modeDEmploi.executer(contexte).stream()
                .map(ArticleDAide::section)
                .filter(section -> section.roles().isEmpty()
                        || section.roles().stream().anyMatch(contexte::possede))
                .toList();
    }

    /**
     * Le métier oriente le ton et le vocabulaire, jamais un droit : celui-ci est déjà tranché.
     *
     * <p>Le libellé est fabriqué ici plutôt que porté par {@code Role} : un rôle est une
     * habilitation, et lui accrocher une formulation destinée à un modèle de langage ferait entrer
     * une préoccupation d'affichage dans le cœur du contrôle d'accès.
     */
    private String metierDe(ContexteAutorisation contexte) {
        for (Role role : Role.values()) {
            if (contexte.possede(role)) {
                return switch (role) {
                    case ROLE_TS_INTERVENANT -> "une intervenante qui suit une cohorte";
                    case ROLE_TS_INSCRIPTION -> "un agent d'inscription";
                    case ROLE_TS_PILOTAGE -> "un pilote clinique";
                    case ROLE_TS_PARC -> "une magasinière responsable du parc d'appareils";
                    case ROLE_TS_EXTRACTION -> "une personne chargée de l'évaluation";
                    case ROLE_TS_ADMINISTRATION -> "une administratrice des comptes";
                    case ROLE_TS_SUPER_ADMIN -> "une personne d'exploitation";
                    case ROLE_TS_MILIEU_VIE -> "le personnel d'un milieu de vie";
                    case ROLE_TS_PARTENAIRE -> "une personne d'un partenaire du réseau";
                    case ROLE_TS_PROCHE -> "un proche aidant";
                    case ROLE_TS_USAGER -> "une personne suivie à domicile";
                };
            }
        }
        return "une personne autorisée";
    }

    private static MoteurDIa decrire(GuideDeLApplication guide) {
        return new MoteurDIa("guide-unique", guide.signature(), "plateforme", LieuDeTraitement.dansLaPlateforme(),
                guide.estFondeSurUnModele(), guide.transmetHorsDuParc());
    }
}
