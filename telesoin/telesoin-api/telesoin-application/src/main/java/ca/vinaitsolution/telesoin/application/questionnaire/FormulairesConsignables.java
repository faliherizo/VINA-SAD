package ca.vinaitsolution.telesoin.application.questionnaire;

import ca.vinaitsolution.telesoin.application.exercice.CatalogueDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotQuestionnaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Catalogue des formulaires cliniques qu'une règle de consignation peut désigner (Devis 4.1, ADR-0056) : les
 * formulaires destinés à l'intervenant, en vigueur aujourd'hui dans l'établissement — ceux que l'écran de
 * saisie propose.
 *
 * <p>Un code inconnu, ou celui d'un formulaire destiné à l'usager, est refusé à l'enregistrement de la règle :
 * ADR-0039 l'acceptait sans le vérifier, et une faute de frappe faisait une règle qui ne visait rien. Un
 * formulaire se publie avant de se réserver.
 */
public final class FormulairesConsignables implements CatalogueDeConsignation {

    private static final Pattern CODE = Pattern.compile("[A-Z0-9][A-Z0-9_-]{0,63}");

    private final DepotQuestionnaires formulaires;
    private final Clock horloge;

    public FormulairesConsignables(DepotQuestionnaires formulaires, Clock horloge) {
        this.formulaires = formulaires;
        this.horloge = horloge;
    }

    @Override
    public NatureDeConsignation nature() {
        return NatureDeConsignation.FICHE_DE_FORMULAIRE;
    }

    @Override
    public List<ReferenceConsignable> references(IdentifiantEtablissement etablissement) {
        return offerts(etablissement).stream()
                .sorted(Comparator.comparing(VersionQuestionnaire::titre))
                .map(version -> new ReferenceConsignable(nature(), version.code(), version.titre(), true))
                .toList();
    }

    @Override
    public String exigerConnue(IdentifiantEtablissement etablissement, String saisie) {
        String code = Optional.ofNullable(saisie).orElse("").strip().toUpperCase(Locale.ROOT);
        if (!CODE.matcher(code).matches()) {
            throw new RegleMetierViolee("refus.application.questionnaire.formulaire-designe-son-code-lettres-chiffres",
                    "Un formulaire se désigne par son code (lettres, chiffres, - et _).");
        }
        if (offerts(etablissement).stream().noneMatch(version -> version.code().equals(code))) {
            throw new RegleMetierViolee("refus.application.questionnaire.formulaire-existe-catalogue-formulaires-cliniques-vigueur-etablissemen",
                    "Le formulaire « {{code}} » n'existe pas au catalogue des formulaires cliniques en vigueur de l'établissement : publiez-le, ou vérifiez son code.",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
        return code;
    }

    private List<VersionQuestionnaire> offerts(IdentifiantEtablissement etablissement) {
        return formulaires.enVigueurPour(etablissement, Destination.INTERVENANT, horloge.instant());
    }
}
