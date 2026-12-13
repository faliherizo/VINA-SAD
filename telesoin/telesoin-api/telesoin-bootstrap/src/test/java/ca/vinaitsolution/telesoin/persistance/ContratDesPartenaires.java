package ca.vinaitsolution.telesoin.persistance;

import static ca.vinaitsolution.telesoin.persistance.DocumentationCliniqueDuContratJpa.a;
import static ca.vinaitsolution.telesoin.persistance.DocumentationCliniqueDuContratJpa.dans;
import static ca.vinaitsolution.telesoin.persistance.PlanificationEtTerrainDuContratJpa.ensemble;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.antivirus.Analyse;
import ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse;
import ca.vinaitsolution.telesoin.domain.facturation.FaitsDuPrestataire;
import ca.vinaitsolution.telesoin.domain.facturation.ServicesDeclaresReconnus;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partenaire.AccesAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.CompteDePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.ConsultationDuPlanPartage;
import ca.vinaitsolution.telesoin.domain.partenaire.CoteDeLEchange;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotDisponibilitesDesPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotInvitationsAuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartagesDePieces;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPiecesDeposees;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPlansPartages;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotReglesDesTypes;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotServicesDeclares;
import ca.vinaitsolution.telesoin.domain.partenaire.DisponibiliteDuPartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.EntenteDePartenariat;
import ca.vinaitsolution.telesoin.domain.partenaire.FormatDePieceDeposee;
import ca.vinaitsolution.telesoin.domain.partenaire.InscriptionAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.InvitationAuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.MessageDeMandat;
import ca.vinaitsolution.telesoin.domain.partenaire.NatureDAvis;
import ca.vinaitsolution.telesoin.domain.partenaire.PartageDePiece;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.PartenaireAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.PlanVise;
import ca.vinaitsolution.telesoin.domain.partenaire.PorteeDeLaLecture;
import ca.vinaitsolution.telesoin.domain.partenaire.ReglesDuTypeDePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.RetraitAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.ServicesRendusDesServicesDeclares;
import ca.vinaitsolution.telesoin.domain.partenaire.Signalement;
import ca.vinaitsolution.telesoin.domain.partenaire.VersionDesReglesDuType;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Contrat des ports des partenaires portés en JPA au lot h-6 (US-609-h6, ADR-0229) — répertoire et versions des
 * fiches, ententes, comptes, mandats et leurs échanges, disponibilités, invitations au portail, pièces partagées et
 * déposées, plans partagés, règles des types et services déclarés —, joué sur chaque SGBD : chaque écrit se relit à
 * l'identique; ce qui s'inscrit une fois (une version, une fin, un retrait, une prise en charge) le reste sous
 * concurrence, sans clé heurtée; une décision en double est refusée; rien ne franchit l'établissement.
 */
public interface ContratDesPartenaires extends PartenairesDuContratJpa {

    LocalDate JOUR = LocalDate.of(2026, 11, 2);

    String EMPREINTE = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

    DepotDisponibilitesDesPartenaires depotDesDisponibilites();

    DepotInvitationsAuPortail depotDesInvitations();

    DepotPartagesDePieces depotDesPartages();

    DepotPiecesDeposees depotDesPiecesDeposees();

    DepotPlansPartages depotDesPlansPartages();

    DepotReglesDesTypes depotDesReglesDesTypes();

    DepotServicesDeclares depotDesServicesDeclares();

    ServicesDeclaresReconnus servicesDeclaresReconnus();

    private DepotPlansPartages plans() {
        return sousLaPortee(DepotPlansPartages.class, depotDesPlansPartages());
    }

    private DepotServicesDeclares declares() {
        return sousLaPortee(DepotServicesDeclares.class, depotDesServicesDeclares());
    }

    /** Un mandat en cours, dans un établissement neuf, avec son partenaire, son entente et son équipe. */
    private Mandat unMandat(IdentifiantEtablissement ici) {
        IdentifiantValeur service = valeur(ici, "service");
        Partenaire partenaire = partenaireInscrit(ici, "EÉSAD Basse-Ville", service);
        return mandatConfie(ententeInscrite(partenaire, service), usagerAuRegistre(ici, "Rita", "Roy"), equipe(ici), 2);
    }

    @Test
    @DisplayName("répertoire : une fiche relue avec ses territoires, ses services et ses responsables dans l'ordre; "
            + "une version ajoutée une fois, même lancée ensemble; rien hors de l'établissement")
    default void repertoireEtVersions() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantValeur aide = valeur(ici, "service");
        Partenaire eesad = partenaireInscrit(ici, "EÉSAD Basse-Ville", aide);
        Partenaire coop = partenaireInscrit(ici, "Coop de soutien", aide);
        Partenaire.Version seconde = eesad.modifier(PartenairesDuContratJpa.fiche("EÉSAD Haute-Ville",
                valeur(ici, "type-partenaire"), Set.of(aide, valeur(ici, "service")), Set.of("Montcalm")), "pil.cote",
                a(5));

        List<Boolean> ajouts = ensemble(() -> sous(ici, () -> depotDesPartenaires().ajouterUneVersion(
                eesad.identifiant(), seconde)));

        assertThat(ajouts).as("une seule écriture comptée").containsOnlyOnce(true).hasSize(FILS);
        Partenaire relu = partenaires().partenaire(dans(ici), eesad.identifiant()).orElseThrow();
        assertThat(relu.versions()).containsExactly(eesad.versions().getFirst(), seconde);
        assertThat(relu.etablissement()).isEqualTo(ici);
        assertThat(partenaires().partenaires(dans(ici))).extracting(Partenaire::identifiant)
                .containsExactlyInAnyOrder(eesad.identifiant(), coop.identifiant());
        assertThat(lignes("partenaire_version", "partenaire_id", eesad.identifiant())).isEqualTo(2);
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        assertThat(partenaires().partenaire(dans(ailleurs), eesad.identifiant())).isEmpty();
        assertThat(partenaires().partenaires(dans(ailleurs))).isEmpty();
    }

    @Test
    @DisplayName("ententes et comptes : relus dans l'ordre; un compte retiré une fois, même lancé ensemble, et le "
            + "rattachement actif est le plus récent qui ne l'est pas")
    default void ententesEtComptes() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantValeur aide = valeur(ici, "service");
        Partenaire eesad = partenaireInscrit(ici, "EÉSAD Basse-Ville", aide);
        EntenteDePartenariat premiere = ententeInscrite(eesad, aide);
        EntenteDePartenariat seconde = new EntenteDePartenariat(UUID.randomUUID(), eesad.identifiant(), ici, "E-2027",
                Set.of(aide, valeur(ici, "service")), LocalDate.of(2027, 1, 1), Optional.of(LocalDate.of(2027, 12, 31)),
                "pil.roy", a(3));
        partenaires().inscrireUneEntente(seconde);
        CompteDePartenaire ancien = new CompteDePartenaire(UUID.randomUUID(), eesad.identifiant(), ici, "julie@eesad",
                "pil.roy", a(4), Optional.empty());
        CompteDePartenaire recent = new CompteDePartenaire(UUID.randomUUID(), eesad.identifiant(), ici, "julie@eesad",
                "pil.roy", a(6), Optional.empty());
        partenaires().rattacher(ancien);
        partenaires().rattacher(recent);
        CompteDePartenaire retire = recent.retirer(new CompteDePartenaire.Retrait("pil.cote", a(8), "Départ"));

        List<Boolean> retraits = ensemble(() -> partenaires().retirer(retire));

        assertThat(retraits).containsOnlyOnce(true);
        assertThat(partenaires().ententes(dans(ici), eesad.identifiant())).containsExactly(seconde, premiere);
        assertThat(partenaires().comptes(dans(ici), eesad.identifiant())).containsExactly(retire, ancien);
        assertThat(partenaires().rattachementActif(dans(ici), "julie@eesad")).contains(ancien);
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        assertThat(partenaires().ententes(dans(ailleurs), eesad.identifiant())).isEmpty();
        assertThat(partenaires().comptes(dans(ailleurs), eesad.identifiant())).isEmpty();
        assertThat(partenaires().rattachementActif(dans(ailleurs), "julie@eesad")).isEmpty();
    }

    @Test
    @DisplayName("mandats : relus par partenaire et par équipe; une fin inscrite une fois, même lancée ensemble; "
            + "messages et signalements suivent leur mandat, une prise en charge une fois")
    default void mandatsEtEchanges() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        Mandat mandat = unMandat(ici);
        IdentifiantEquipe autre = equipe(ici);
        EntenteDePartenariat entente = partenaires().ententes(dans(ici), mandat.partenaire()).getFirst();
        Mandat second = mandatConfie(entente, mandat.usager(), autre, 9);
        Mandat termine = mandat.terminer(new Mandat.Fin("chef.roy", a(20), "Objectifs atteints"));
        MessageDeMandat message = new MessageDeMandat(UUID.randomUUID(), mandat.identifiant(), "chef.roy",
                CoteDeLEchange.ETABLISSEMENT, a(10), "Visite reportée à jeudi.");
        Signalement signalement = new Signalement(UUID.randomUUID(), mandat.identifiant(), valeur(ici, "nature"),
                "Chute sans blessure", "julie@eesad", a(11), Optional.empty());
        sous(ici, () -> {
            depotDesMandats().ecrire(message);
            depotDesMandats().signaler(signalement);
            return null;
        });
        Signalement pris = signalement.prendreEnCharge(new Signalement.PriseEnCharge("chef.roy", a(12), "Rappel"));

        List<Boolean> fins = ensemble(() -> mandats().terminer(termine));
        List<Boolean> prises = ensemble(() -> sous(ici, () -> depotDesMandats().prendreEnCharge(pris)));

        assertThat(fins).containsOnlyOnce(true);
        assertThat(prises).containsOnlyOnce(true);
        assertThat(mandats().mandat(dans(ici), mandat.identifiant())).contains(termine);
        assertThat(mandats().duPartenaire(dans(ici), mandat.partenaire())).containsExactly(second, termine);
        assertThat(mandats().desEquipes(dans(ici), PorteeDeLecture.equipes(Set.of(autre)))).containsExactly(second);
        assertThat(mandats().desEquipes(dans(ici), PorteeDeLecture.equipes(Set.of()))).isEmpty();
        assertThat(mandats().desEquipes(dans(ici), PorteeDeLecture.toutLEtablissement()))
                .containsExactly(second, termine);
        List<UUID> lesDeux = List.of(mandat.identifiant(), second.identifiant());
        assertThat(mandats().messages(dans(ici), lesDeux)).containsExactly(message);
        assertThat(mandats().messages(dans(ici), List.of())).isEmpty();
        assertThat(mandats().signalement(dans(ici), signalement.identifiant())).contains(pris);
        assertThat(mandats().signalements(dans(ici), lesDeux)).containsExactly(pris);
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        assertThat(mandats().mandat(dans(ailleurs), mandat.identifiant())).isEmpty();
        assertThat(mandats().desEquipes(dans(ailleurs), PorteeDeLecture.toutLEtablissement())).isEmpty();
        assertThat(mandats().messages(dans(ailleurs), lesDeux)).isEmpty();
        assertThat(mandats().signalements(dans(ailleurs), lesDeux)).isEmpty();
    }

    @Test
    @DisplayName("mandats : sous un mandat qu'un autre établissement ne voit pas, ni message ni signalement ne "
            + "s'écrit, et rien ne s'y termine")
    default void rienNeFranchitLeMandat() {
        IdentifiantEtablissement ici = etablissementNeuf();
        Mandat mandat = unMandat(ici);
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        UUID message = UUID.randomUUID();

        sous(ailleurs, () -> {
            depotDesMandats().ecrire(new MessageDeMandat(message, mandat.identifiant(), "intrus",
                    CoteDeLEchange.ETABLISSEMENT, a(10), "Intrusion"));
            return null;
        });

        assertThat(lignes("mandat_message", "identifiant", message)).isZero();
        Mandat termine = mandat.terminer(new Mandat.Fin("intrus", a(20), "Intrusion"));
        assertThat(sous(ailleurs, () -> depotDesMandats().terminer(new Mandat(termine.identifiant(), ailleurs,
                termine.partenaire(), termine.entente(), termine.orientation(), termine.demande(), termine.usager(),
                termine.equipe(), termine.service(), termine.acceptePar(), termine.confieLe(), termine.fin()))))
                .isFalse();
        assertThat(mandats().mandat(dans(ici), mandat.identifiant())).contains(mandat);
    }

    @Test
    @DisplayName("disponibilités et invitations : relues depuis un jour, la plus récente d'abord; seuls les avis "
            + "d'invitations remises sont signalés")
    default void disponibilitesEtInvitations() {
        IdentifiantEtablissement ici = etablissementNeuf();
        Partenaire eesad = partenaireInscrit(ici, "EÉSAD Basse-Ville", valeur(ici, "service"));
        DisponibiliteDuPartenaire passee = new DisponibiliteDuPartenaire(UUID.randomUUID(), ici, eesad.identifiant(),
                JOUR.minusDays(20), JOUR.minusDays(10), 3, null, "julie@eesad", a(1));
        DisponibiliteDuPartenaire ancienne = new DisponibiliteDuPartenaire(UUID.randomUUID(), ici, eesad.identifiant(),
                JOUR, JOUR.plusDays(6), 4, "Matin seulement", "julie@eesad", a(2));
        DisponibiliteDuPartenaire recente = new DisponibiliteDuPartenaire(UUID.randomUUID(), ici, eesad.identifiant(),
                JOUR.minusDays(1), JOUR.plusDays(13), 0, null, "julie@eesad", a(3));
        DepotDisponibilitesDesPartenaires disponibilites = sousLaPortee(DepotDisponibilitesDesPartenaires.class,
                depotDesDisponibilites());
        List.of(passee, ancienne, recente).forEach(disponibilites::ajouter);
        InvitationAuPortail.CleDAvis remis = new InvitationAuPortail.CleDAvis(NatureDAvis.MESSAGE_RECU,
                UUID.randomUUID(), a(4));
        InvitationAuPortail.CleDAvis echoue = new InvitationAuPortail.CleDAvis(NatureDAvis.NOUVELLE_DEMANDE,
                UUID.randomUUID(), a(5));
        DepotInvitationsAuPortail invitations = sousLaPortee(DepotInvitationsAuPortail.class, depotDesInvitations());
        invitations.consigner(new InvitationAuPortail(UUID.randomUUID(), ici, eesad.identifiant(),
                "accueil@eesad.example", Set.of(remis), a(6), true));
        invitations.consigner(new InvitationAuPortail(UUID.randomUUID(), ici, eesad.identifiant(),
                "accueil@eesad.example", Set.of(echoue), a(7), false));

        assertThat(disponibilites.depuis(dans(ici), eesad.identifiant(), JOUR)).containsExactly(recente, ancienne);
        assertThat(invitations.signales(ici, eesad.identifiant())).containsExactly(remis);
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        assertThat(disponibilites.depuis(dans(ailleurs), eesad.identifiant(), JOUR)).isEmpty();
        assertThat(invitations.signales(ailleurs, eesad.identifiant())).isEmpty();
    }

    @Test
    @DisplayName("pièces : un partage retiré une fois, le second retrait refusé; un dépôt relu avec son empreinte, "
            + "décidé une fois")
    default void partagesEtDepots() {
        IdentifiantEtablissement ici = etablissementNeuf();
        Mandat mandat = unMandat(ici);
        DepotPartagesDePieces partages = sousLaPortee(DepotPartagesDePieces.class, depotDesPartages());
        PartageDePiece partage = new PartageDePiece(UUID.randomUUID(), ici, mandat.identifiant(), mandat.partenaire(),
                mandat.usager(), UUID.randomUUID(), "chef.roy", a(3), Optional.empty());
        PartageDePiece garde = new PartageDePiece(UUID.randomUUID(), ici, mandat.identifiant(), mandat.partenaire(),
                mandat.usager(), UUID.randomUUID(), "chef.roy", a(4), Optional.empty());
        partages.ajouter(partage);
        partages.ajouter(garde);
        PartageDePiece retire = partage.retirer(new PartageDePiece.Retrait("chef.roy", a(5), "Pièce périmée"));
        partages.retirer(retire);
        DepotPiecesDeposees depots = sousLaPortee(DepotPiecesDeposees.class, depotDesPiecesDeposees());
        PieceDeposeeParLePartenaire depose = PieceDeposeeParLePartenaire.deposer(UUID.randomUUID(), mandat,
                new PieceDeposeeParLePartenaire.Fichier("Rapport de visite", "rapport.pdf", FormatDePieceDeposee.PDF,
                        2_048, EMPREINTE), new Analyse(EtatDAnalyse.SAIN, "aucune menace"),
                new PieceDeposeeParLePartenaire.Trace("julie@eesad", a(6)));
        depots.ajouter(depose);
        PieceDeposeeParLePartenaire accepte = depose.accepter(UUID.randomUUID(), UUID.randomUUID(), "chef.roy", a(7));
        depots.decider(accepte);

        assertThatThrownBy(() -> partages.retirer(retire)).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> depots.decider(depose.refuser("Illisible", "chef.cote", a(8))))
                .isInstanceOf(DataIntegrityViolationException.class);
        List<UUID> leMandat = List.of(mandat.identifiant());
        assertThat(partages.partage(dans(ici), partage.identifiant())).contains(retire);
        assertThat(partages.desMandats(dans(ici), leMandat)).containsExactlyInAnyOrder(retire, garde);
        assertThat(depots.depot(dans(ici), depose.identifiant())).contains(accepte);
        assertThat(depots.desMandats(dans(ici), leMandat)).containsExactly(accepte);
        assertThat(depots.desMandats(dans(ici), List.of())).isEmpty();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        assertThat(partages.partage(dans(ailleurs), partage.identifiant())).isEmpty();
        assertThat(partages.desMandats(dans(ailleurs), leMandat)).isEmpty();
        assertThat(depots.depot(dans(ailleurs), depose.identifiant())).isEmpty();
    }

    @Test
    @DisplayName("plans partagés : une nomination et un accès retirés une fois, même lancés ensemble; relus par plan, "
            + "par partenaire et par usager avec leurs consultations")
    default void plansPartages() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        Partenaire eesad = partenaireInscrit(ici, "EÉSAD Basse-Ville", valeur(ici, "service"));
        IdentifiantUsager usager = usagerAuRegistre(ici, "Rita", "Roy");
        PlanVise vise = new PlanVise(UUID.randomUUID(), usager);
        PartenaireAuPlan nomination = new PartenaireAuPlan(UUID.randomUUID(), ici, vise,
                new PartenaireAuPlan.Engagement(eesad.identifiant(), "Aide au bain", Optional.of("Julie Roy")),
                new InscriptionAuPlan("chef.roy", a(1)), Optional.empty());
        plans().nommer(nomination);
        AccesAuPlan acces = AccesAuPlan.accorder(UUID.randomUUID(), nomination,
                new AccesAuPlan.Lecture(PorteeDeLaLecture.ELEMENTS_QUI_LE_CONCERNENT, JOUR.plusDays(30)),
                new InscriptionAuPlan("chef.roy", a(2)), JOUR);
        plans().accorder(acces);
        ConsultationDuPlanPartage consultation = new ConsultationDuPlanPartage(UUID.randomUUID(), ici,
                acces.identifiant(), vise, "julie@eesad", a(3), 2);
        plans().consigner(consultation);
        AccesAuPlan accesRetire = acces.retirer(new RetraitAuPlan("chef.roy", a(4), "Fin du suivi"));
        PartenaireAuPlan nominationRetiree = nomination.retirer(new RetraitAuPlan("chef.roy", a(5), "Fin du suivi"));

        assertThat(ensemble(() -> plans().retirer(accesRetire))).containsOnlyOnce(true);
        assertThat(ensemble(() -> plans().retirer(nominationRetiree))).containsOnlyOnce(true);

        assertThat(plans().nomination(dans(ici), nomination.identifiant())).contains(nominationRetiree);
        assertThat(plans().acces(dans(ici), acces.identifiant())).contains(accesRetire);
        assertThat(plans().nominationsDuPlan(dans(ici), vise.plan())).containsExactly(nominationRetiree);
        assertThat(plans().accesDuPlan(dans(ici), vise.plan())).containsExactly(accesRetire);
        assertThat(plans().accesDuPartenaire(dans(ici), eesad.identifiant())).containsExactly(accesRetire);
        assertThat(plans().consultationsDuPlan(dans(ici), vise.plan())).containsExactly(consultation);
        assertThat(plans().deLUsager(dans(ici), usager)).isEqualTo(new DepotPlansPartages.DeLUsager(
                List.of(nominationRetiree), List.of(accesRetire), List.of(consultation)));
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        assertThat(plans().nomination(dans(ailleurs), nomination.identifiant())).isEmpty();
        assertThat(plans().acces(dans(ailleurs), acces.identifiant())).isEmpty();
        assertThat(plans().deLUsager(dans(ailleurs), usager)).isEqualTo(new DepotPlansPartages.DeLUsager(List.of(),
                List.of(), List.of()));
    }

    @Test
    @DisplayName("règles des types : une version publiée une fois, relue en vigueur et dans l'historique, la plus "
            + "récente d'abord; un numéro déjà publié n'écrit rien")
    default void reglesDesTypes() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantValeur eesad = valeur(ici, "type-partenaire");
        IdentifiantValeur coop = valeur(ici, "type-partenaire");
        DepotReglesDesTypes regles = sousLaPortee(DepotReglesDesTypes.class, depotDesReglesDesTypes());
        VersionDesReglesDuType premiere = VersionDesReglesDuType.premiere(ici, eesad,
                ReglesDuTypeDePartenaire.fermees(), new VersionDesReglesDuType.Signature("pil.roy", a(1), "Départ"));
        VersionDesReglesDuType seconde = premiere.suivante(new ReglesDuTypeDePartenaire(Set.of(), Set.of(), Set.of(),
                Set.of(), Optional.of(90), null, List.of(), Optional.of(3), false),
                new VersionDesReglesDuType.Signature("pil.cote", a(2), "Révision"));
        VersionDesReglesDuType deLaCoop = VersionDesReglesDuType.premiere(ici, coop,
                ReglesDuTypeDePartenaire.fermees(), new VersionDesReglesDuType.Signature("pil.roy", a(3), "Départ"));

        assertThat(regles.publier(premiere)).isTrue();
        assertThat(regles.publier(seconde)).isTrue();
        assertThat(regles.publier(deLaCoop)).isTrue();
        assertThat(regles.publier(seconde)).as("numéro déjà publié").isFalse();

        assertThat(regles.enVigueur(dans(ici), eesad)).contains(seconde);
        assertThat(regles.versions(dans(ici), eesad)).containsExactly(seconde, premiere);
        assertThat(regles.enVigueurDeLEtablissement(dans(ici))).containsExactlyInAnyOrder(seconde, deLaCoop);
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        assertThat(regles.enVigueur(dans(ailleurs), eesad)).isEmpty();
        assertThat(regles.enVigueurDeLEtablissement(dans(ailleurs))).isEmpty();
    }

    @Test
    @DisplayName("services déclarés : décidés une fois; reconnus comptés pour le prestataire tant qu'ils ne sont pas "
            + "rattachés à un service rendu; rien hors de l'établissement")
    default void servicesDeclares() {
        IdentifiantEtablissement ici = etablissementNeuf();
        Mandat mandat = unMandat(ici);
        ServiceDeclareParLePartenaire.Declaration declaration = new ServiceDeclareParLePartenaire.Declaration(
                "julie@eesad", a(30), JOUR, JOUR.minusDays(5));
        ServiceDeclareParLePartenaire reconnu = ServiceDeclareParLePartenaire.declarer(UUID.randomUUID(), mandat,
                new ServiceDeclareParLePartenaire.Prestation(JOUR.minusDays(2), 90, "Aide au bain"), declaration);
        ServiceDeclareParLePartenaire rattache = ServiceDeclareParLePartenaire.declarer(UUID.randomUUID(), mandat,
                new ServiceDeclareParLePartenaire.Prestation(JOUR.minusDays(1), 45, "Courses"), declaration);
        ServiceDeclareParLePartenaire conteste = ServiceDeclareParLePartenaire.declarer(UUID.randomUUID(), mandat,
                new ServiceDeclareParLePartenaire.Prestation(JOUR, 30, "Ménage"), declaration);
        List.of(reconnu, rattache, conteste).forEach(declares()::declarer);
        ServiceDeclareParLePartenaire.Decision oui = new ServiceDeclareParLePartenaire.Decision(true, null,
                "chef.roy", a(40));
        ServiceDeclareParLePartenaire reconnuDecide = reconnu.decider(oui);
        ServiceDeclareParLePartenaire rattacheDecide = rattache.decider(oui);
        ServiceDeclareParLePartenaire contesteDecide = conteste.decider(new ServiceDeclareParLePartenaire.Decision(
                false, "Non prévu au plan", "chef.roy", a(41)));
        List.of(reconnuDecide, rattacheDecide, contesteDecide).forEach(declares()::decider);
        declares().rattacher(rattacheDecide, new ServicesRendusDesServicesDeclares.Rattachement(UUID.randomUUID(),
                UUID.randomUUID()));

        assertThatThrownBy(() -> declares().decider(reconnuDecide)).isInstanceOf(DataIntegrityViolationException.class);
        assertThat(declares().service(dans(ici), reconnu.identifiant())).contains(reconnuDecide);
        assertThat(declares().desMandats(dans(ici), List.of(mandat.identifiant())))
                .containsExactlyInAnyOrder(reconnuDecide, rattacheDecide, contesteDecide);
        assertThat(sous(ici, () -> servicesDeclaresReconnus().duPrestataire(dans(ici), mandat.partenaire(),
                JOUR.minusDays(7), JOUR))).containsExactly(new FaitsDuPrestataire.Realise(mandat.usager(),
                mandat.service(), JOUR.minusDays(2), Duration.ofMinutes(90), FaitsDuPrestataire.RenduPar.LE_PRESTATAIRE));
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        assertThat(declares().service(dans(ailleurs), reconnu.identifiant())).isEmpty();
        assertThat(sous(ailleurs, () -> servicesDeclaresReconnus().duPrestataire(dans(ailleurs),
                mandat.partenaire(), JOUR.minusDays(7), JOUR))).isEmpty();
    }

    @Test
    @DisplayName("règles des types : deux publications du même numéro lancées ensemble, une seule l'emporte, l'autre "
            + "n'écrit rien ou est refusée par la règle métier « rechargez »")
    default void publicationsSimultanees() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        VersionDesReglesDuType premiere = VersionDesReglesDuType.premiere(ici, valeur(ici, "type-partenaire"),
                ReglesDuTypeDePartenaire.fermees(), new VersionDesReglesDuType.Signature("pil.roy", a(1), "Départ"));
        DepotReglesDesTypes regles = sousLaPortee(DepotReglesDesTypes.class, depotDesReglesDesTypes());

        List<String> issues = ensemble(() -> {
            try {
                return String.valueOf(regles.publier(premiere));
            } catch (RegleMetierViolee refus) {
                return "refus";
            }
        });

        assertThat(issues).containsOnlyOnce("true").doesNotContainNull();
        assertThat(regles.versions(dans(ici), premiere.type())).containsExactly(premiere);
    }
}
