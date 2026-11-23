package ca.vinaitsolution.telesoin.application.interfacage;

import ca.vinaitsolution.telesoin.domain.interfacage.CodeDErreurHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.EnTeteHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.EvenementDIdentite;
import ca.vinaitsolution.telesoin.domain.interfacage.IdentiteRecue;
import ca.vinaitsolution.telesoin.domain.interfacage.RefusHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.ReglesDesSituations.IdentifiantDuPatient;
import ca.vinaitsolution.telesoin.domain.interfacage.TraitementDeMessage;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.usager.ChangementDeChamp;
import ca.vinaitsolution.telesoin.domain.usager.ContenuDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.DepotDoublonsDUsagers;
import ca.vinaitsolution.telesoin.domain.usager.DepotFichesUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotHistoriqueDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.DoublonDUsagers;
import ca.vinaitsolution.telesoin.domain.usager.FicheUsager;
import ca.vinaitsolution.telesoin.domain.usager.IdentifiantSource;
import ca.vinaitsolution.telesoin.domain.usager.ModificationDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Le dossier de l'usager tenu à jour par l'index patient maître (critères 3.1, 19.7 et 19.9, ADR-0065), sur un flux
 * dont le traitement est {@code index-patient}. A28, A31, A04 et A08 : le dossier est retrouvé par l'identifiant de
 * l'index (système source {@code IPM}), sinon rapproché par le NAM, sinon créé; son identité est mise à jour, et chaque
 * changement entre à l'historique de la fiche. A47 remplace l'identifiant de l'index. A40 et A24 proposent un doublon à
 * l'équipe quand les deux dossiers existent ici — rien ne se fusionne d'office; A37 annule la fusion ou écarte le
 * doublon. Un NAM reçu qui est celui d'un autre dossier n'écrase rien : il propose un doublon.
 */
public class SynchroniserAvecLIndexPatient implements TraitementDeMessage {

    /** Le traitement que nomme un flux de l'index patient. */
    public static final String CODE = "index-patient";
    static final String SYSTEME = "IPM";
    static final String AUTEUR = "systeme:index-patient";

    private final Registres registres;
    private final Function<IdentifiantEtablissement, List<ValeurDeReferentiel>> systemes;
    private final Supplier<UUID> identifiants;

    /** Le registre des usagers, leurs fiches et leur historique, et les doublons. */
    public record Registres(DepotUsagers usagers, DepotFichesUsager fiches, DepotHistoriqueDeLaFiche historique,
                            DepotDoublonsDUsagers doublons) {
    }

    public SynchroniserAvecLIndexPatient(Registres registres,
                                         Function<IdentifiantEtablissement, List<ValeurDeReferentiel>> systemes,
                                         Supplier<UUID> identifiants) {
        this.registres = registres;
        this.systemes = systemes;
        this.identifiants = identifiants;
    }

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public boolean prendEnCharge(EnTeteHl7 entete) {
        return EvenementDIdentite.EVENEMENTS.contains(entete.typeEtEvenement());
    }

    @Override
    public String traiter(ContexteAutorisation contexte, Recu recu) {
        Geste geste = new Geste(contexte, systeme(contexte), recu);
        return switch (EvenementDIdentite.lire(recu.message())) {
            case EvenementDIdentite.Enregistrement enregistrement -> enregistrer(geste, enregistrement.identite());
            case EvenementDIdentite.ChangementDIdentifiant changement -> changer(geste, changement);
            case EvenementDIdentite.Fusion fusion -> fusionner(geste, fusion);
            case EvenementDIdentite.Lien lien -> lier(geste, lien);
            case EvenementDIdentite.Deliaison deliaison -> delier(geste, deliaison);
        };
    }

    /** Ce qu'un traitement a sous la main : le contexte, le système source de l'index, le message. */
    private record Geste(ContexteAutorisation contexte, ValeurDeReferentiel systeme, Recu recu) {

        Optional<String> identifiantDe(List<IdentifiantDuPatient> identifiants) {
            return identifiants.stream().filter(identifiant -> identifiant.autorite().equals(systeme.code())
                    || identifiant.autorite().equals(systeme.codeExterne())).map(IdentifiantDuPatient::valeur)
                    .findFirst();
        }

        Instant instant() {
            return recu.recuLe();
        }
    }

    private ValeurDeReferentiel systeme(ContexteAutorisation contexte) {
        return systemes.apply(contexte.etablissement()).stream().filter(ValeurDeReferentiel::active)
                .filter(valeur -> SYSTEME.equals(valeur.code()) || SYSTEME.equals(valeur.codeExterne())).findFirst()
                .orElseThrow(() -> RefusHl7.erreur(CodeDErreurHl7.ERREUR_INTERNE, "",
                        "Le système source « IPM » n'est pas déclaré au référentiel des systèmes sources."));
    }

    private Optional<IdentifiantUsager> porteur(Geste geste, List<IdentifiantDuPatient> identifiants) {
        return geste.identifiantDe(identifiants).flatMap(valeur -> registres.fiches().porteurDeLIdentifiant(
                geste.contexte(), new IdentifiantSource(geste.systeme().id(), valeur)));
    }

    private String enregistrer(Geste geste, IdentiteRecue identite) {
        Optional<IdentifiantUsager> parIndex = porteur(geste, identite.identifiants());
        if (parIndex.isPresent()) {
            return identite.enIdentite().map(complete -> mettreAJour(geste, parIndex.get(), complete))
                    .orElse("Identité incomplète : le dossier, retrouvé par l'index, est inchangé.");
        }
        Usager.Identite complete = identite.enIdentite().orElseThrow(() -> RefusHl7.erreur(
                CodeDErreurHl7.CHAMP_REQUIS_ABSENT, "PID", "NAM, nom, prénom et date de naissance sont requis pour "
                        + "rapprocher ou créer un dossier."));
        Optional<Usager> parNam = registres.usagers().parNam(geste.contexte(), complete.nam());
        if (parNam.isPresent()) {
            String issue = mettreAJour(geste, parNam.get().identifiant(), complete);
            rattacher(geste, parNam.get().identifiant(), geste.identifiantDe(identite.identifiants()));
            return "Dossier rapproché par le NAM. " + issue;
        }
        Usager cree = Usager.inscrire(geste.contexte().etablissement(), complete, SourceUsager.INDEX_PATIENT,
                geste.instant(), AUTEUR);
        registres.usagers().enregistrer(cree);
        rattacher(geste, cree.identifiant(), geste.identifiantDe(identite.identifiants()));
        return "Dossier créé depuis l'index patient.";
    }

    private String mettreAJour(Geste geste, IdentifiantUsager usager, Usager.Identite recue) {
        Usager dossier = registres.usagers().parIdentifiant(geste.contexte(), usager).orElseThrow();
        Optional<Usager> autre = registres.usagers().parNam(geste.contexte(), recue.nam())
                .filter(porteur -> !porteur.identifiant().equals(usager));
        if (autre.isPresent()) {
            return proposer(geste, usager, autre.get().identifiant(), DoublonDUsagers.Origine.RAPPROCHEMENT)
                    + " Le NAM reçu est celui d'un autre dossier : l'identité n'est pas mise à jour.";
        }
        Usager.Identite avant = dossier.identite();
        List<ChangementDeChamp> changements = ChangementDeChamp.deLIdentite(avant, recue);
        if (changements.isEmpty()) {
            return "Identité inchangée.";
        }
        dossier.decrire(recue, SourceUsager.INDEX_PATIENT, geste.instant());
        registres.usagers().enregistrer(dossier);
        registres.historique().ajouter(new ModificationDeLaFiche(usager, dossier.etablissement(), AUTEUR,
                geste.instant(), changements));
        return "Identité mise à jour (" + changements.size() + " champ(s)).";
    }

    /** Porte (ou remplace) l'identifiant de l'index à la fiche du dossier. */
    private void rattacher(Geste geste, IdentifiantUsager usager, Optional<String> valeur) {
        if (valeur.isEmpty()) {
            return;
        }
        FicheUsager fiche = registres.fiches().deLUsager(geste.contexte(), usager)
                .orElseGet(() -> FicheUsager.vierge(usager, geste.contexte().etablissement()));
        ContenuDeLaFiche contenu = fiche.contenu();
        List<IdentifiantSource> identifiants = new ArrayList<>(contenu.identifiantsSources().stream()
                .filter(identifiant -> !identifiant.systeme().equals(geste.systeme().id())).toList());
        identifiants.add(new IdentifiantSource(geste.systeme().id(), valeur.get()));
        ContenuDeLaFiche nouveau = new ContenuDeLaFiche(contenu.numeroDeDossier(), contenu.langue(),
                contenu.preferences(), contenu.adresses(), contenu.personnesRessources(), identifiants);
        fiche.reviser(fiche.version(), nouveau, identifiant -> identifiant.equals(geste.systeme().id())
                        ? geste.systeme().libelles().francais() : identifiant.valeur().toString(), AUTEUR,
                geste.instant()).ifPresent(registres.fiches()::enregistrer);
    }

    private String changer(Geste geste, EvenementDIdentite.ChangementDIdentifiant changement) {
        IdentifiantUsager usager = porteur(geste, changement.anciens()).orElseThrow(() -> RefusHl7.erreur(
                CodeDErreurHl7.IDENTIFIANT_INCONNU, "MRG", "Aucun dossier ne porte l'identifiant précédent (MRG-1)."));
        rattacher(geste, usager, geste.identifiantDe(changement.nouvelle().identifiants()));
        changement.nouvelle().enIdentite().ifPresent(complete -> mettreAJour(geste, usager, complete));
        return "Identifiant de l'index remplacé.";
    }

    private String fusionner(Geste geste, EvenementDIdentite.Fusion fusion) {
        Optional<IdentifiantUsager> verse = porteur(geste, fusion.absorbe());
        if (verse.isEmpty()) {
            return "Sans incidence : le dossier versé (MRG-1) n'existe pas ici.";
        }
        Optional<IdentifiantUsager> conserve = porteur(geste, fusion.survivant().identifiants());
        if (conserve.isEmpty()) {
            rattacher(geste, verse.get(), geste.identifiantDe(fusion.survivant().identifiants()));
            return "Dossier rattaché à l'identifiant conservé par l'index.";
        }
        return proposer(geste, conserve.get(), verse.get(), DoublonDUsagers.Origine.FUSION_A40);
    }

    private String lier(Geste geste, EvenementDIdentite.Lien lien) {
        Optional<IdentifiantUsager> premier = porteur(geste, lien.premier().identifiants());
        Optional<IdentifiantUsager> second = porteur(geste, lien.second().identifiants());
        if (premier.isEmpty() || second.isEmpty() || premier.equals(second)) {
            return "Sans incidence : les deux dossiers liés ne sont pas tous deux ici.";
        }
        return proposer(geste, premier.get(), second.get(), DoublonDUsagers.Origine.LIEN_A24);
    }

    private String delier(Geste geste, EvenementDIdentite.Deliaison deliaison) {
        Optional<IdentifiantUsager> premier = porteur(geste, deliaison.premier().identifiants());
        Optional<IdentifiantUsager> second = porteur(geste, deliaison.second().identifiants());
        if (premier.isEmpty() || second.isEmpty()) {
            return "Sans incidence : les deux dossiers déliés ne sont pas tous deux ici.";
        }
        String motif = "Déliaison reçue de l'index patient (A37).";
        int defaits = 0;
        for (DoublonDUsagers doublon : registres.doublons().entre(geste.contexte(), premier.get(), second.get())) {
            Optional<DoublonDUsagers> decide = switch (doublon.etat()) {
                case FUSIONNE -> Optional.of(doublon.annuler(motif, AUTEUR, geste.instant()));
                case PROPOSE -> Optional.of(doublon.ecarter(motif, AUTEUR, geste.instant()));
                default -> Optional.empty();
            };
            decide.ifPresent(registres.doublons()::decider);
            defaits += decide.isPresent() ? 1 : 0;
        }
        return defaits + " doublon(s) défait(s) : les deux dossiers sont distincts.";
    }

    private String proposer(Geste geste, IdentifiantUsager conserve, IdentifiantUsager verse,
                            DoublonDUsagers.Origine origine) {
        boolean connu = registres.doublons().entre(geste.contexte(), conserve, verse).stream()
                .anyMatch(doublon -> doublon.etat() == DoublonDUsagers.Etat.PROPOSE
                        || doublon.etat() == DoublonDUsagers.Etat.FUSIONNE);
        if (connu) {
            return "Doublon déjà connu de l'équipe.";
        }
        registres.doublons().signaler(new DoublonDUsagers(identifiants.get(), geste.contexte().etablissement(),
                conserve, verse, origine, Optional.of(geste.recu().identifiant()), geste.instant(), List.of()));
        return "Doublon proposé à l'équipe (" + origine.enClair() + ").";
    }
}
