package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.signature.DocumentAHorodater;
import ca.vinaitsolution.telesoin.domain.signature.ExigenceDHorodatage;
import java.util.Arrays;
import java.util.List;

/**
 * L'horodatage exigé de chaque document, lu dans les paramètres de l'établissement en vigueur (US-653, DYN-05,
 * ADR-0273) : un paramètre par document, au module socle qui porte déjà les voies de signature (ADR-0242).
 */
public final class ExigencesDHorodatageParParametre implements ExigencesDHorodatage {

    private final ParametresDEtablissement parametres;

    public ExigencesDHorodatageParParametre(ParametresDEtablissement parametres) {
        this.parametres = parametres;
    }

    @Override
    public ExigenceDHorodatage exigence(IdentifiantEtablissement etablissement, DocumentAHorodater document) {
        return parametres.enVigueur(etablissement, VoiesDeSignatureParParametre.MODULE).valeur(document.parametre())
                .map(ExigenceDHorodatage::de).orElse(document.recommandee());
    }

    /** Les paramètres à déclarer, un par document, à la valeur que recommande l'analyse. */
    public static List<ChampDeConfiguration> champs() {
        String[] choix = ExigenceDHorodatage.codes().toArray(String[]::new);
        return Arrays.stream(DocumentAHorodater.values()).map(document -> ChampDeConfiguration.choix(
                document.parametre(), document.recommandee().code(), choix)).toList();
    }
}
