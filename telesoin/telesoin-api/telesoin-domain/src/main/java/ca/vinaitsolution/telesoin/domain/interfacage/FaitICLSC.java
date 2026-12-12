package ca.vinaitsolution.telesoin.domain.interfacage;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.UUID;

/**
 * Une statistique à transmettre à I-CLSC (critère 2.6, ADR-0064, ADR-0170) : une intervention réalisée par un
 * intervenant assigné, ou la correction d'une telle intervention. L'addenda 1 (Q22, Q23) borne le périmètre : seules les
 * <strong>interventions directes ou indirectes SAD</strong> des intervenants assignés produisent une statistique — la
 * création d'une demande, son statut ou sa fermeture n'en produisent pas. Le fait est tiré d'une version de service
 * rendu, et sa clé — celle de la version — fait qu'il n'est transmis qu'une fois. Il ne part que si l'usager porte un
 * identifiant I-CLSC : I-CLSC reste le système source des redditions (19.8), et ne reçoit que ce qu'il sait rattacher.
 *
 * @param cle              clé de la version source, unique dans l'établissement (« SRV-VER:… »)
 * @param identifiantICLSC identifiant de l'usager dans I-CLSC
 * @param objet            le service rendu dont il s'agit, commun à l'intervention et à ses corrections
 * @param codeDeService    code du service dans la nomenclature I-CLSC (code externe de la valeur, à défaut son code)
 * @param prestation       qui l'a rendue, de quel type, avec quelle issue et quelle durée
 */
public record FaitICLSC(String cle, Nature nature, String identifiantICLSC, UUID objet, Instant survenu,
                        String codeDeService, Prestation prestation) {

    /** Ce que le fait dit à I-CLSC : une intervention, ou la correction d'une intervention déjà dite. */
    public enum Nature {
        INTERVENTION,
        CORRECTION
    }

    /** Directe (avec l'usager : visite, appel, téléconsultation) ou indirecte (coordination, rencontre). */
    public enum TypeDIntervention {
        DIRECTE,
        INDIRECTE
    }

    /**
     * La prestation : son type, l'intervenant assigné qui l'a rendue, l'issue consignée (réalisée, partiellement
     * réalisée — ou, pour une correction, ce qu'elle devient), la durée réalisée, en minutes (zéro sans réalisation),
     * et — addenda 3, Q19 (ADR-0233) — le mode de réalisation selon le cadre normatif : le code externe de la valeur du
     * référentiel « mode-de-realisation », à défaut son code, ou {@link #MODE_NON_PRECISE} si le service rendu ne le
     * dit pas.
     */
    public record Prestation(TypeDIntervention type, String intervenant, String issue, int dureeMinutes,
                             String modeDeRealisation) {

        /** Le mode d'un service rendu qui ne le dit pas : tout service rendu avant l'addenda 3. */
        public static final String MODE_NON_PRECISE = "NON_PRECISE";

        /** Une prestation dont le mode de réalisation n'est pas précisé. */
        public Prestation(TypeDIntervention type, String intervenant, String issue, int dureeMinutes) {
            this(type, intervenant, issue, dureeMinutes, MODE_NON_PRECISE);
        }

        public Prestation {
            modeDeRealisation = modeDeRealisation == null || modeDeRealisation.isBlank() ? MODE_NON_PRECISE
                    : modeDeRealisation.strip();
            if (type == null || intervenant == null || intervenant.isBlank() || issue == null || issue.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.interfacage.statistique-sans-intervenant-assigne",
                        "Une statistique I-CLSC nomme le type d'intervention, l'intervenant assigné et l'issue.");
            }
            if (dureeMinutes < 0) {
                throw new RegleMetierViolee("refus.domaine.interfacage.statistique-duree-negative",
                        "La durée d'une intervention transmise à I-CLSC n'est jamais négative.");
            }
        }
    }

    public FaitICLSC {
        if (cle == null || cle.isBlank() || nature == null || objet == null || survenu == null || prestation == null) {
            throw new RegleMetierViolee("refus.domaine.interfacage.statistique-incomplete",
                    "Une statistique I-CLSC a une clé, une nature, un objet, une date et une prestation.");
        }
        if (identifiantICLSC == null || identifiantICLSC.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.interfacage.statistique-sans-identifiant-iclsc",
                    "Une statistique I-CLSC nomme l'usager par son identifiant I-CLSC.");
        }
        codeDeService = codeDeService == null ? "" : codeDeService;
    }
}
