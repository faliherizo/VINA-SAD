package ca.vinaitsolution.telesoin.application.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.questionnaire.OrigineDuPreremplissage;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Sources tirées de l'identité de l'usager au registre : date de naissance, nom, prénom, NAM, téléphone. La date de
 * la donnée est celle de la dernière modification de l'identité, à défaut celle de son inscription. Le prénom et le
 * NAM s'ajoutent avec US-614 (ADR-0217); la fiche SAD (langue, adresses, personnes-ressources) a sa propre famille.
 */
public class SourcesDeLaFicheUsager implements SourcesDuDossier {

    public static final String DATE_DE_NAISSANCE = "USAGER.DATE_DE_NAISSANCE";
    public static final String NOM = "USAGER.NOM";
    public static final String PRENOM = "USAGER.PRENOM";
    public static final String NAM = "USAGER.NAM";
    public static final String TELEPHONE = "USAGER.TELEPHONE";

    private static final Map<String, Function<Usager, Optional<String>>> LECTURES = Map.of(
            DATE_DE_NAISSANCE, usager -> Optional.ofNullable(usager.dateDeNaissance()).map(Object::toString),
            NOM, usager -> Optional.of(usager.nomAffichage()),
            PRENOM, usager -> Optional.ofNullable(usager.prenom()),
            NAM, usager -> Optional.ofNullable(usager.nam()).map(Object::toString),
            TELEPHONE, Usager::telephone);

    private final DepotUsagers usagers;

    public SourcesDeLaFicheUsager(DepotUsagers usagers) {
        this.usagers = usagers;
    }

    @Override
    public List<SourceDeclaree> declarees() {
        return List.of(
                new SourceDeclaree(DATE_DE_NAISSANCE, "Date de naissance (fiche de l'usager)", TypeQuestion.DATE),
                new SourceDeclaree(NOM, "Nom (fiche de l'usager)", TypeQuestion.TEXTE),
                new SourceDeclaree(PRENOM, "Prénom (fiche de l'usager)", TypeQuestion.TEXTE),
                new SourceDeclaree(NAM, "Numéro d'assurance maladie (fiche de l'usager)", TypeQuestion.TEXTE),
                new SourceDeclaree(TELEPHONE, "Téléphone (fiche de l'usager)", TypeQuestion.TEXTE));
    }

    @Override
    public Map<String, OrigineDuPreremplissage> lire(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                     Set<String> codes, Instant maintenant) {
        Map<String, OrigineDuPreremplissage> lues = new LinkedHashMap<>();
        Optional<Usager> fiche = codes.stream().anyMatch(LECTURES::containsKey)
                ? usagers.parIdentifiant(contexte, usager) : Optional.empty();
        fiche.ifPresent(lue -> declarees().stream().filter(source -> codes.contains(source.code()))
                .forEach(source -> LECTURES.get(source.code()).apply(lue).ifPresent(valeur ->
                        lues.put(source.code(), new OrigineDuPreremplissage(source.code(), source.libelle(), valeur,
                                lue.modifieA().orElse(lue.creeA()))))));
        return lues;
    }
}
