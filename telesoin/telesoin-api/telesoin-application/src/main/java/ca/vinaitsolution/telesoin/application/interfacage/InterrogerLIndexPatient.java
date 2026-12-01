package ca.vinaitsolution.telesoin.application.interfacage;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.cles.ChiffrementDesDonnees;
import ca.vinaitsolution.telesoin.domain.continuite.TransactionUnique;
import ca.vinaitsolution.telesoin.domain.interfacage.CodeDErreurHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotMessagesDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.DirectionDeMessage;
import ca.vinaitsolution.telesoin.domain.interfacage.EmetteurHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.IdentiteRecue;
import ca.vinaitsolution.telesoin.domain.interfacage.IndexPatientIndisponible;
import ca.vinaitsolution.telesoin.domain.interfacage.InterrogationQbp;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface.Traitement;
import ca.vinaitsolution.telesoin.domain.interfacage.RefusHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.ReglesDesSituations.IdentifiantDuPatient;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.usager.DepotFichesUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.IdentifiantSource;
import ca.vinaitsolution.telesoin.domain.usager.RapprochementUsager;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Interroger l'index patient maître depuis l'inscription d'un usager (critère 19.9, ADR-0111) : QBP^Q22 émis par MLLP,
 * RSP^K22 lu, chaque personne comparée au registre. La personne qui inscrit choisit : une fiche se crée, ou reçoit
 * l'identifiant de l'index si elle concorde; une fiche qui diffère n'est ni écrasée ni fusionnée.
 *
 * <p>Chaque interrogation est consignée au journal d'interface, chiffrée, avec son issue : réponses, aucune, refus de
 * l'index ou absence de réponse.
 */
public class InterrogerLIndexPatient implements SuivreLesInterfaces.RepriseSortante {

    /** Le flux sortant des interrogations, au journal d'interface. */
    public static final String FLUX = "index-patient-interrogation";
    /** Les critères d'une interrogation déjà composée n'ont plus à se lire : seule sa réponse compte. */
    private static final InterrogationQbp.Criteres DEJA_COMPOSEE = new InterrogationQbp.Criteres(Optional.of("-"),
            Optional.empty(), "", "", Optional.empty());
    static final String INSCRIRE = "usager.usagers.inscrire";

    private final Sorties sorties;
    private final Registres registres;
    private final Function<IdentifiantEtablissement, ZoneId> fuseaux;
    private final Clock horloge;

    /** Par où l'interrogation part, où elle se consigne, et comment elle se chiffre. */
    public record Sorties(EmetteurHl7 emetteur, DepotMessagesDInterface journal, ChiffrementDesDonnees chiffrement,
                          Supplier<UUID> identifiants) {
    }

    /** Le registre et les fiches, les systèmes sources de l'établissement, la transaction qui lie fiche et identifiant. */
    public record Registres(DepotUsagers usagers, DepotFichesUsager fiches,
                            Function<IdentifiantEtablissement, List<ValeurDeReferentiel>> systemes,
                            TransactionUnique transaction) {
    }

    /** Ce que la personne cherche. */
    public record Recherche(String nam, String nom, String prenom, LocalDate dateDeNaissance) {
    }

    /** Où en est une personne de l'index au registre : à créer, concordante, différente, ou inutilisable. */
    public enum Issue {
        NOUVEAU, IDENTIQUE, DIVERGENT, INCOMPLET
    }

    /** Une personne que l'index propose; les écarts ne sont donnés que si une fiche existe. */
    public record VuePersonne(String identifiant, String nam, String nom, String prenom, LocalDate dateDeNaissance,
                              String telephone, Issue issue, List<RapprochementUsager.Ecart> ecarts) {
    }

    public record VueReponse(List<VuePersonne> personnes, int illisibles, boolean limiteAtteinte) {
    }

    /** La fiche créée ou rapprochée. */
    public record VueRetenue(String usager, boolean creee) {
    }

    public InterrogerLIndexPatient(Sorties sorties, Registres registres,
                                   Function<IdentifiantEtablissement, ZoneId> fuseaux, Clock horloge) {
        this.sorties = sorties;
        this.registres = registres;
        this.fuseaux = fuseaux;
        this.horloge = horloge;
    }

    @Journalise(ActeJournalise.INTERROGER_L_INDEX_PATIENT)
    public VueReponse chercher(ContexteAutorisation contexte, Recherche recherche) {
        contexte.exigerPermission(INSCRIRE, Role.ROLE_TS_INSCRIPTION);
        InterrogationQbp.Reponse reponse = interroger(contexte, new InterrogationQbp.Criteres(
                Optional.ofNullable(recherche.nam()).filter(nam -> !nam.isBlank())
                        .map(nam -> new NumeroAssuranceMaladie(nam).valeur()), Optional.empty(),
                recherche.nom(), recherche.prenom(), Optional.ofNullable(recherche.dateDeNaissance())));
        ValeurDeReferentiel systeme = systeme(contexte);
        List<VuePersonne> personnes = reponse.personnes().stream()
                .map(personne -> vue(contexte, systeme, personne)).toList();
        return new VueReponse(personnes, reponse.illisibles(),
                personnes.size() + reponse.illisibles() >= InterrogationQbp.LIMITE);
    }

    /** Retient la personne que l'index connaît sous cet identifiant, relue de l'index et non de l'écran. */
    @Journalise(ActeJournalise.INSCRIRE_USAGER)
    public VueRetenue retenir(ContexteAutorisation contexte, String identifiant) {
        contexte.exigerPermission(INSCRIRE, Role.ROLE_TS_INSCRIPTION);
        ValeurDeReferentiel systeme = systeme(contexte);
        IdentiteRecue personne = interroger(contexte, new InterrogationQbp.Criteres(Optional.empty(), Optional.of(
                new IdentifiantDuPatient(identifiant, autorite(systeme))), "", "", Optional.empty())).personnes().stream()
                .filter(recue -> identifiantDe(systeme, recue).filter(identifiant::equals).isPresent()).findFirst()
                .orElseThrow(() -> new RegleMetierViolee("refus.application.interfacage.index-patient-connait-plus-personne-cherchez-nouveau",
                        "L'index patient ne connaît plus cette personne : cherchez-la "
                        + "de nouveau."));
        Usager.Identite identite = personne.enIdentite().orElseThrow(() -> new RegleMetierViolee("refus.application.interfacage.identite-recue-index-incomplete-inscrivez-personne-main",
                "L'identité reçue de l'index est incomplète : inscrivez la personne à la main."));
        Optional<Usager> local = registres.usagers().parNam(contexte, identite.nam());
        exigerSansConflit(contexte, systeme, identifiant, local);
        if (local.isPresent() && RapprochementUsager.comparer(sansCourriel(identite, local.get()), local)
                .demandeUnArbitrage()) {
            throw new RegleMetierViolee("refus.application.interfacage.fiche-registre-differe-index-patient-corrigez-autre",
                    "La fiche du registre diffère de l'index patient : corrigez l'une ou l'autre. "
                    + "Rien n'a été écrasé.");
        }
        return registres.transaction().executer(() -> rattacher(contexte, identite, local,
                new IdentifiantDeLIndex(systeme, identifiant, contexte.identifiantUtilisateur(), horloge.instant())));
    }

    /** Réémet une interrogation restée sans réponse : elle dit si l'index répond de nouveau, rien d'autre. */
    @Override
    public MessageDInterface reprendre(MessageDInterface message, String par) {
        String contenu = new String(sorties.chiffrement().dechiffrer(message.etablissement(), sorties.journal()
                .contenu(ContexteAutorisation.systeme(message.etablissement()), message.identifiant())),
                StandardCharsets.UTF_8);
        MessageDInterface suite = message.reprendre(emettre(new InterrogationQbp(
                message.provenance().identifiantDeMessage(), "", DEJA_COMPOSEE), contenu, par).traitement());
        sorties.journal().ajouter(suite);
        return suite;
    }

    private record Echange(Traitement traitement, Optional<InterrogationQbp.Reponse> reponse) {
    }

    private InterrogationQbp.Reponse interroger(ContexteAutorisation contexte, InterrogationQbp.Criteres criteres) {
        UUID identifiant = sorties.identifiants().get();
        Instant maintenant = horloge.instant();
        InterrogationQbp interrogation = new InterrogationQbp(identifiant.toString(), contexte.etablissement().code(),
                criteres);
        String contenu = interrogation.composer(maintenant, fuseaux.apply(contexte.etablissement()));
        Echange echange = emettre(interrogation, contenu, contexte.identifiantUtilisateur());
        MessageDInterface consignee = new MessageDInterface(identifiant, contexte.etablissement(), FLUX,
                DirectionDeMessage.SORTANT, new MessageDInterface.Provenance(MoteurHl7.APPLICATION, "QBP^Q22",
                identifiant.toString(), "2.5", Optional.of(maintenant)), maintenant, MoteurHl7.empreinte(contenu),
                List.of(echange.traitement()));
        sorties.journal().consigner(consignee, sorties.chiffrement().chiffrer(contexte.etablissement(),
                contenu.getBytes(StandardCharsets.UTF_8)));
        return echange.reponse().orElseThrow(() -> new IndexPatientIndisponible(echange.traitement().description()));
    }

    private Echange emettre(InterrogationQbp interrogation, String contenu, String par) {
        try {
            InterrogationQbp.Reponse reponse = interrogation.lire(sorties.emetteur().envoyer(contenu));
            return new Echange(Traitement.traite(reponse.personnes().size() + " personne(s) proposée(s) par l'index.",
                    par, horloge.instant()), Optional.of(reponse));
        } catch (IndexPatientIndisponible refusee) {
            return refus(refusee.getMessage(), par);
        } catch (RuntimeException injoignable) {
            return refus("L'index patient ne répond pas (" + injoignable.getClass().getSimpleName()
                    + ") : réessayez, ou inscrivez la personne à la main.", par);
        }
    }

    private Echange refus(String explication, String par) {
        return new Echange(Traitement.refuse(RefusHl7.erreur(CodeDErreurHl7.ERREUR_INTERNE, "", explication), par,
                horloge.instant()), Optional.empty());
    }

    private VueRetenue rattacher(ContexteAutorisation contexte, Usager.Identite identite, Optional<Usager> local,
                                 IdentifiantDeLIndex identifiant) {
        Usager usager = local.orElseGet(() -> Usager.inscrire(contexte.etablissement(), identite,
                SourceUsager.INDEX_PATIENT, identifiant.instant(), contexte.identifiantUtilisateur()));
        if (local.isEmpty()) {
            registres.usagers().enregistrer(usager);
        }
        identifiant.porter(registres.fiches(), contexte, usager.identifiant());
        return new VueRetenue(usager.identifiant().toString(), local.isEmpty());
    }

    /** Un identifiant de l'index déjà porté par une autre fiche est un doublon à examiner, jamais un déplacement. */
    private void exigerSansConflit(ContexteAutorisation contexte, ValeurDeReferentiel systeme, String identifiant,
                                   Optional<Usager> local) {
        Optional<IdentifiantUsager> porteur = registres.fiches().porteurDeLIdentifiant(contexte,
                new IdentifiantSource(systeme.id(), identifiant));
        if (porteur.isPresent() && !porteur.equals(local.map(Usager::identifiant))) {
            throw new RegleMetierViolee("refus.application.interfacage.autre-fiche-porte-deja-identifiant-index-examinez",
                    "Une autre fiche porte déjà cet identifiant de l'index : examinez le doublon. "
                    + "Rien n'a été changé.");
        }
    }

    private VuePersonne vue(ContexteAutorisation contexte, ValeurDeReferentiel systeme, IdentiteRecue personne) {
        Optional<String> identifiant = identifiantDe(systeme, personne);
        Optional<Usager.Identite> identite = personne.enIdentite();
        RapprochementUsager rapprochement = identite.map(complete -> {
            Optional<Usager> local = registres.usagers().parNam(contexte, complete.nam());
            return RapprochementUsager.comparer(local.map(fiche -> sansCourriel(complete, fiche)).orElse(complete),
                    local);
        }).orElse(null);
        Issue issue = rapprochement == null || identifiant.isEmpty() ? Issue.INCOMPLET
                : Issue.valueOf(rapprochement.issue().name());
        return new VuePersonne(identifiant.orElse(null), personne.nam().map(NumeroAssuranceMaladie::valeur).orElse(null),
                personne.nom(), personne.prenom(), personne.naissance().orElse(null), personne.telephone().orElse(null),
                issue, issue == Issue.DIVERGENT ? rapprochement.ecarts().stream()
                .filter(RapprochementUsager.Ecart::differe).toList() : List.of());
    }

    /** L'index ne dit pas le courriel : celui de la fiche n'est pas un écart. */
    private static Usager.Identite sansCourriel(Usager.Identite identite, Usager local) {
        return new Usager.Identite(identite.nam(), identite.nom(), identite.prenom(), identite.dateDeNaissance(),
                identite.telephone() == null ? local.identite().telephone() : identite.telephone(),
                local.identite().courriel());
    }

    private static Optional<String> identifiantDe(ValeurDeReferentiel systeme, IdentiteRecue personne) {
        return personne.identifiantDe(systeme.code()).or(() -> Optional.ofNullable(systeme.codeExterne())
                .flatMap(personne::identifiantDe));
    }

    private static String autorite(ValeurDeReferentiel systeme) {
        return systeme.codeExterne() == null || systeme.codeExterne().isBlank() ? systeme.code() : systeme.codeExterne();
    }

    private ValeurDeReferentiel systeme(ContexteAutorisation contexte) {
        return registres.systemes().apply(contexte.etablissement()).stream().filter(ValeurDeReferentiel::active)
                .filter(valeur -> SynchroniserAvecLIndexPatient.SYSTEME.equals(valeur.code())
                        || SynchroniserAvecLIndexPatient.SYSTEME.equals(valeur.codeExterne())).findFirst()
                .orElseThrow(() -> new IndexPatientIndisponible("Le système source « IPM » n'est pas déclaré au "
                        + "référentiel des systèmes sources."));
    }
}
