package ca.vinaitsolution.telesoin.domain.interfacage;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Un fait à transmettre à I-CLSC (critère 2.6, ADR-0064) : l'ouverture d'une demande, un changement de statut, une
 * assignation, une fermeture, une intervention réalisée ou sa correction. Il est tiré d'une ligne de la plateforme, et
 * sa clé — celle de la ligne — fait qu'il n'est transmis qu'une fois. Il ne part que si l'usager porte un identifiant
 * I-CLSC : I-CLSC reste le système source des redditions (19.8), et ne reçoit que ce qu'il sait rattacher.
 *
 * @param cle             clé de la ligne source, unique dans l'établissement (« DEM-EVT:… », « SRV-VER:… »)
 * @param identifiantICLSC identifiant de l'usager dans I-CLSC
 * @param objet           la demande ou le service rendu dont il s'agit
 * @param codeDeService   code du service dans la nomenclature I-CLSC (code externe de la valeur, à défaut son code)
 * @param detail          l'état, l'intervenant assigné ou la durée réalisée en minutes, selon la nature
 */
public record FaitICLSC(String cle, Nature nature, String identifiantICLSC, UUID objet, Instant survenu,
                        String codeDeService, String detail) {

    private static final Pattern INTERDIT = Pattern.compile("[|\\r\\n]");

    /** Ce que le fait dit à I-CLSC. */
    public enum Nature {
        OUVERTURE,
        STATUT,
        ASSIGNATION,
        FERMETURE,
        INTERVENTION,
        CORRECTION
    }

    public FaitICLSC {
        if (cle == null || cle.isBlank() || nature == null || objet == null || survenu == null) {
            throw new RegleMetierViolee("Un fait I-CLSC a une clé, une nature, un objet et une date.");
        }
        if (identifiantICLSC == null || identifiantICLSC.isBlank()) {
            throw new RegleMetierViolee("Un fait I-CLSC nomme l'usager par son identifiant I-CLSC.");
        }
        codeDeService = codeDeService == null ? "" : codeDeService;
        detail = detail == null ? "" : detail;
    }

    /** La ligne du lot : les séparateurs et fins de ligne d'une valeur sont remplacés, jamais transmis tels quels. */
    String ligne() {
        return String.join("|", "FA", nature.name(), propre(cle), propre(identifiantICLSC), objet.toString(),
                survenu.toString(), propre(codeDeService), propre(detail));
    }

    private static String propre(String valeur) {
        return INTERDIT.matcher(valeur).replaceAll("/");
    }
}
