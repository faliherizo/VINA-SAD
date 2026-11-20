package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotQuestionnaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReponseQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.signature.DocumentSignable;
import ca.vinaitsolution.telesoin.domain.signature.FormeCanonique;
import ca.vinaitsolution.telesoin.domain.signature.TypeDeDocument;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Les fiches de formulaire clinique, comme documents signables (critères 4.3 et 4.8, ADR-0032, ADR-0041).
 *
 * <p>Rangée avec la signature (module « dossier-sante », qui requiert les questionnaires) et non avec les
 * formulaires : le module « questionnaires » ne requiert pas le dossier de santé.
 *
 * <p>Seules les fiches d'un formulaire destiné à l'intervenant se signent : la réponse d'un usager à son
 * questionnaire n'est pas un document clinique de son auteur. Une fiche est déjà écrite une fois pour
 * toutes; la signature la lie par son empreinte. La fiche est cherchée parmi les plus récentes de
 * l'usager, comme la liste qui la montre.
 */
public class FichesDeFormulaireSignables implements SourceDeDocuments {

    public static final TypeDeDocument TYPE = new TypeDeDocument("fiche-de-formulaire");

    /** Autant que la liste des fiches de l'usager en montre, et un peu plus. */
    private static final int FICHES_PARCOURUES = 500;

    private final DepotQuestionnaires depot;

    public FichesDeFormulaireSignables(DepotQuestionnaires depot) {
        this.depot = depot;
    }

    @Override
    public TypeDeDocument type() {
        return TYPE;
    }

    @Override
    public String libelle() {
        return "Fiche de formulaire clinique";
    }

    @Override
    public Optional<DocumentSignable> document(ContexteAutorisation contexte, IdentifiantUsager usager,
                                               String identifiant) {
        Optional<ReponseQuestionnaire> fiche = depot.reponsesDe(contexte, usager, FICHES_PARCOURUES).stream()
                .filter(reponse -> reponse.identifiant().toString().equals(identifiant))
                .filter(reponse -> reponse.etablissement().equals(contexte.etablissement()))
                .findFirst();
        return fiche.flatMap(reponse -> depot.version(contexte.etablissement(), reponse.codeQuestionnaire(),
                        reponse.numeroVersion())
                .filter(version -> version.destination() == Destination.INTERVENANT)
                .map(version -> document(reponse, version, identifiant)));
    }

    private static DocumentSignable document(ReponseQuestionnaire fiche, VersionQuestionnaire version,
                                             String identifiant) {
        FormeCanonique forme = FormeCanonique.de(TYPE)
                .ligne("fiche", fiche.identifiant())
                .ligne("usager", fiche.usager().valeur())
                .ligne("formulaire", fiche.codeQuestionnaire())
                .ligne("version", fiche.numeroVersion())
                .ligne("rempliA", fiche.repondueA())
                .ligne("auteur", fiche.auteur())
                .ligne("modeCollecte", fiche.modeCollecte());
        for (Map.Entry<String, String> reponse : new TreeMap<>(fiche.reponses()).entrySet()) {
            forme.ligne("reponse." + reponse.getKey(), reponse.getValue());
        }
        return new DocumentSignable(new DocumentSignable.Reference(TYPE, identifiant), fiche.etablissement(),
                fiche.usager(), fiche.auteur(), version.titre(), forme.texte());
    }
}
