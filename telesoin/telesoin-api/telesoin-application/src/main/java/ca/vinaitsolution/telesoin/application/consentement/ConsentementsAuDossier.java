package ca.vinaitsolution.telesoin.application.consentement;

import ca.vinaitsolution.telesoin.application.chronologie.LectureDUneRubrique;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.chronologie.ElementDeChronologie;
import ca.vinaitsolution.telesoin.domain.chronologie.ModificationDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDeLHistorique;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDeLaChronologie;
import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.DepotDeclarationsDeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.FinaliteDeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Les déclarations de consentement par finalité dans la chronologie et l'historique du dossier
 * (critères 3.4, 3.6 et 16.18 du Devis, ADR-0028, ADR-0042), sous les droits de leur propre lecture
 * ({@link GererLesConsentementsParFinalite#consulter}) : la consultation des consentements.
 *
 * <p>Chaque accord, refus ou révocation se range à l'instant où il a été recueilli, avec sa preuve —
 * moyen, version du texte, motif s'il y en a un. Une révocation ne remplace pas l'accord qu'elle retire :
 * les deux se lisent.
 */
public class ConsentementsAuDossier implements SourceDeLaChronologie, SourceDeLHistorique {

    private static final RubriqueDuDossier RUBRIQUE = RubriqueDuDossier.CONSENTEMENT;
    private static final Map<DeclarationDeConsentement.Nature, String> NATURES = new EnumMap<>(Map.of(
            DeclarationDeConsentement.Nature.ACCORD, "Accord",
            DeclarationDeConsentement.Nature.REFUS, "Refus",
            DeclarationDeConsentement.Nature.REVOCATION, "Révocation"));

    private final DepotDeclarationsDeConsentement depot;
    private final ConsulterLesReferentiels referentiels;

    public ConsentementsAuDossier(DepotDeclarationsDeConsentement depot, ConsulterLesReferentiels referentiels) {
        this.depot = depot;
        this.referentiels = referentiels;
    }

    @Override
    public CleDeModule module() {
        return new CleDeModule("usager");
    }

    @Override
    public Set<RubriqueDuDossier> rubriques() {
        return Set.of(RUBRIQUE);
    }

    @Override
    public boolean estLisible(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return LectureDUneRubrique.estLisible(() -> exigerLaLecture(contexte));
    }

    @Override
    public List<ElementDeChronologie> elements(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return LectureDUneRubrique.siLisible(() -> exigerLaLecture(contexte), () -> {
            Libelles libelles = libelles(contexte);
            return depot.deLUsager(contexte.etablissement(), usager).stream()
                    .map(declaration -> ElementDeChronologie.de(
                            new ElementDeChronologie.Reference(declaration.identifiant().toString(), RUBRIQUE),
                            new ElementDeChronologie.Contenu(titre(declaration, libelles), preuve(declaration, libelles)),
                            new ElementDeChronologie.Imputation(declaration.preuve().recueilliPar(), Optional.empty(),
                                    declaration.preuve().survenueA(), declaration.preuve().survenueA())))
                    .toList();
        });
    }

    @Override
    public List<ModificationDuDossier> modifications(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return LectureDUneRubrique.siLisible(() -> exigerLaLecture(contexte), () -> {
            Libelles libelles = libelles(contexte);
            return depot.deLUsager(contexte.etablissement(), usager).stream()
                    .map(declaration -> new ModificationDuDossier(
                            new ElementDeChronologie.Reference(declaration.identifiant().toString(), RUBRIQUE),
                            new ModificationDuDossier.Description("Consentement — "
                                    + libelles.finalites().apply(declaration.finalite()).libelles().francais(),
                                    List.of(NATURES.get(declaration.nature()) + " consigné", preuve(declaration, libelles))),
                            declaration.preuve().recueilliPar(), declaration.preuve().survenueA()))
                    .toList();
        });
    }

    private static void exigerLaLecture(ContexteAutorisation contexte) {
        contexte.exigerPermission("usager.consentements.consulter", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE,
                Role.ROLE_TS_INSCRIPTION);
    }

    private Libelles libelles(ContexteAutorisation contexte) {
        return new Libelles(referentiels.resolveur(contexte.etablissement(), FinaliteDeConsentement.REFERENTIEL),
                referentiels.resolveur(contexte.etablissement(), FinaliteDeConsentement.REFERENTIEL_DU_MOYEN));
    }

    private static String titre(DeclarationDeConsentement declaration, Libelles libelles) {
        return "%s — %s".formatted(NATURES.get(declaration.nature()),
                libelles.finalites().apply(declaration.finalite()).libelles().francais());
    }

    /** Le moyen de recueil, la version du texte présenté, le motif : ce qui fait la preuve. */
    private static String preuve(DeclarationDeConsentement declaration, Libelles libelles) {
        List<String> preuve = new ArrayList<>();
        preuve.add("Recueilli par : " + libelles.moyens().apply(declaration.preuve().moyen()).libelles().francais());
        declaration.preuve().versionDuTexteEventuelle().ifPresent(version -> preuve.add("Texte : " + version));
        declaration.preuve().motifEventuel().ifPresent(motif -> preuve.add("Motif : " + motif));
        return String.join("\n", preuve);
    }

    private record Libelles(Function<IdentifiantValeur, ValeurDeReferentiel> finalites,
                            Function<IdentifiantValeur, ValeurDeReferentiel> moyens) {
    }
}
