package ca.vinaitsolution.telesoin.persistance;

import static ca.vinaitsolution.telesoin.persistance.InterfacesEtEchangesDuContratJpa.contexte;
import static ca.vinaitsolution.telesoin.persistance.InterfacesEtEchangesDuContratJpa.issuesEnsemble;
import static ca.vinaitsolution.telesoin.persistance.InterfacesEtEchangesDuContratJpa.namValide;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.communication.echanges.AppelDeFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotAppelsDeFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotEchanges;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Fil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.RoleDansLeFil;
import ca.vinaitsolution.telesoin.domain.interfacage.ChangementDeSituation;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotChangementsDeSituation;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotFaitsICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.FaitICLSCPropose;
import ca.vinaitsolution.telesoin.domain.interfacage.FaitRecuDICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.NatureDeSituation;
import ca.vinaitsolution.telesoin.domain.interfacage.NoteATransmettre;
import ca.vinaitsolution.telesoin.domain.interfacage.SourcesDCI;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.ChampRsipa;
import ca.vinaitsolution.telesoin.domain.usager.ContenuDEvaluationRsipa;
import ca.vinaitsolution.telesoin.domain.usager.DepotDoublonsDUsagers;
import ca.vinaitsolution.telesoin.domain.usager.DepotEvaluationsRsipa;
import ca.vinaitsolution.telesoin.domain.usager.DepotFormatsRsipa;
import ca.vinaitsolution.telesoin.domain.usager.DoublonDUsagers;
import ca.vinaitsolution.telesoin.domain.usager.EcritureDesDatesRsipa;
import ca.vinaitsolution.telesoin.domain.usager.EncodageRsipa;
import ca.vinaitsolution.telesoin.domain.usager.EvaluationRsipa;
import ca.vinaitsolution.telesoin.domain.usager.FormatDImportRsipa;
import ca.vinaitsolution.telesoin.domain.usager.ProfilIsoSmaf;
import ca.vinaitsolution.telesoin.domain.usager.SeparateurRsipa;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Contrat des ports des interfaces et des échanges portés en JPA au lot h-9 (US-609-h9, ADR-0229) qu'aucun contrat
 * commun aux doubles ne couvre — changements de situation, doublons d'usagers, faits reçus de l'I-CLSC, notes à verser
 * au DCI — et des écritures simultanées de tous : chaque écrit se relit à l'identique, dans son ordre; une écriture
 * idempotente ne s'inscrit qu'une fois même lancée ensemble, sans erreur; une décision ou une version en double est
 * refusée comme avant; rien ne franchit l'établissement.
 */
public interface ContratDesInterfacesEtDesEchanges extends InterfacesEtEchangesDuContratJpa {

    DepotChangementsDeSituation depotDesChangements();

    DepotDoublonsDUsagers depotDesDoublons();

    DepotFaitsICLSC depotDesFaits();

    SourcesDCI sourcesDCI();

    DepotEvaluationsRsipa depotDesEvaluations();

    DepotFormatsRsipa depotDesFormats();

    DepotEchanges depotDesEchanges();

    DepotAppelsDeFil depotDesAppelsDeFil();

    private static ChangementDeSituation changement(IdentifiantEtablissement ici, IdentifiantUsager usager, UUID message,
                                                    Instant le) {
        return new ChangementDeSituation(UUID.randomUUID(), ici, usager, NatureDeSituation.HOSPITALISATION, le,
                new ChangementDeSituation.Signalement(message, "DCI", le, "A01", "V-1"), Optional.empty());
    }

    private static ChangementDeSituation.Decision ecarte(String motif) {
        return new ChangementDeSituation.Decision(ChangementDeSituation.Issue.ECARTE, Optional.empty(), motif,
                "pil.h9", LE);
    }

    @Test
    @DisplayName("changements : signalés, décidés, annulés puis pris en acte, relus à chaque geste et dans l'ordre")
    default void changementsDeSituation() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotChangementsDeSituation depot = sousLaPortee(DepotChangementsDeSituation.class, depotDesChangements());
        UUID admission = messageDInterface(ici, "ADT^A01");
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        ChangementDeSituation decide = changement(ici, usager, admission, LE);
        ChangementDeSituation aDecider = changement(ici, usager, admission, LE.plusSeconds(1));
        ChangementDeSituation suspendu = changement(ici, usager, admission, LE.minusSeconds(1));
        depot.signaler(decide);
        depot.signaler(aDecider);
        depot.signaler(suspendu);
        decide = decide.decider(ecarte("Connu"));
        depot.decider(decide);
        UUID suspension = UUID.randomUUID();
        suspendu = suspendu.decider(new ChangementDeSituation.Decision(ChangementDeSituation.Issue.SUSPENDU,
                Optional.of(suspension), "Hospitalisée", "pil.h9", LE));
        depot.decider(suspendu);

        assertThat(depot.recents(contexte(ici), false, 10)).containsExactly(aDecider, decide, suspendu);
        assertThat(depot.recents(contexte(ici), false, 1)).containsExactly(aDecider);
        assertThat(depot.recents(contexte(ici), true, 10)).containsExactly(aDecider);
        assertThat(depot.parIdentifiant(contexte(ici), suspendu.identifiant())).contains(suspendu);
        assertThat(depot.annulables(contexte(ici), usager, "DCI", "A03")).isEmpty();
        assertThat(depot.annulables(contexte(ici), usager, "AUTRE", "A01")).isEmpty();
        assertThat(depot.annulables(contexte(ici), usager, "DCI", "A01")).containsExactly(aDecider, decide, suspendu);

        ChangementDeSituation annule = decide.annuler(messageDInterface(ici, "ADT^A11"), "DCI", LE.plusSeconds(60));
        depot.annuler(annule);
        assertThat(depot.annulables(contexte(ici), usager, "DCI", "A01")).containsExactly(aDecider, suspendu);
        assertThat(depot.recents(contexte(ici), true, 10)).as("à décider : les plus anciens d'abord")
                .containsExactly(annule, aDecider);
        assertThat(depot.recents(contexte(ici), false, 10)).containsExactly(aDecider, annule, suspendu);
        ChangementDeSituation pris = annule.prendreActe(new ChangementDeSituation.PriseEnActe("Vu", "pil.h9", LE));
        depot.prendreActe(pris);
        assertThat(depot.recents(contexte(ici), true, 10)).containsExactly(aDecider);
        assertThat(depot.parIdentifiant(contexte(ici), pris.identifiant())).contains(pris);
        ChangementDeSituation deuxFois = annule;
        assertThatThrownBy(() -> depot.annuler(deuxFois)).isInstanceOf(DataIntegrityViolationException.class);

        assertThat(depot.parIdentifiant(contexte(ailleurs), pris.identifiant())).isEmpty();
        assertThat(depot.recents(contexte(ailleurs), false, 10)).isEmpty();
        assertThat(depot.annulables(contexte(ailleurs), usager, "DCI", "A01")).isEmpty();
    }

    @Test
    @DisplayName("doublons : signalés, décidés à la suite, relus entre deux dossiers ou par l'un; une décision "
            + "simultanée au même rang n'est retenue qu'une fois")
    default void doublonsDUsagers() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotDoublonsDUsagers depot = sousLaPortee(DepotDoublonsDUsagers.class, depotDesDoublons());
        IdentifiantUsager a = new IdentifiantUsager(UUID.randomUUID());
        IdentifiantUsager b = new IdentifiantUsager(UUID.randomUUID());
        IdentifiantUsager c = new IdentifiantUsager(UUID.randomUUID());
        DoublonDUsagers fusion = new DoublonDUsagers(UUID.randomUUID(), ici, a, b, DoublonDUsagers.Origine.FUSION_A40,
                Optional.of(messageDInterface(ici, "ADT^A40")), LE, List.of());
        DoublonDUsagers rapprochement = new DoublonDUsagers(UUID.randomUUID(), ici, c, a,
                DoublonDUsagers.Origine.RAPPROCHEMENT, Optional.empty(), LE.plusSeconds(1), List.of());
        depot.signaler(fusion);
        depot.signaler(rapprochement);

        DoublonDUsagers ecarte = rapprochement.ecarter("Deux personnes", "pil.h9", LE.plusSeconds(2));
        assertThat(issuesEnsemble(() -> {
            depot.decider(ecarte);
            return "décidé";
        })).containsOnlyOnce("décidé").filteredOn(issue -> !"décidé".equals(issue))
                .allSatisfy(issue -> assertThat(issue).isInstanceOf(DataIntegrityViolationException.class));
        DoublonDUsagers fusionne = fusion.fusionner("Même personne", "pil.h9", LE.plusSeconds(3));
        depot.decider(fusionne);
        DoublonDUsagers annule = fusionne.annuler("Fusion défaite", "pil.h9", LE.plusSeconds(4));
        depot.decider(annule);

        assertThat(depot.parIdentifiant(contexte(ici), fusion.identifiant())).contains(annule);
        assertThat(depot.entre(contexte(ici), b, a)).containsExactly(annule);
        assertThat(depot.entre(contexte(ici), a, b)).containsExactly(annule);
        assertThat(depot.entre(contexte(ici), b, c)).isEmpty();
        assertThat(depot.quiNomment(contexte(ici), a)).containsExactlyInAnyOrder(annule, ecarte);
        assertThat(depot.recents(contexte(ici), false, 10)).containsExactly(ecarte, annule);
        assertThat(depot.recents(contexte(ici), false, 1)).containsExactly(ecarte);
        assertThat(depot.recents(contexte(ici), true, 10)).isEmpty();
        assertThat(depot.quiNomment(contexte(ailleurs), a)).isEmpty();
        assertThat(depot.parIdentifiant(contexte(ailleurs), fusion.identifiant())).isEmpty();
    }

    private static FaitICLSCPropose fait(IdentifiantEtablissement ici, String cle, UUID lot, Instant recu,
                                         Instant survenu) {
        return new FaitICLSCPropose(UUID.randomUUID(), ici, new IdentifiantUsager(UUID.randomUUID()),
                new FaitRecuDICLSC(cle, FaitRecuDICLSC.Nature.EPISODE, "ICLSC-1", "Épisode SAD", survenu, "SAD", null),
                lot, recu, Optional.empty());
    }

    @Test
    @DisplayName("faits I-CLSC : une clé ne se propose qu'une fois, même ensemble; décidés, relus après les faits à "
            + "décider")
    default void faitsICLSC() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotFaitsICLSC depot = sousLaPortee(DepotFaitsICLSC.class, depotDesFaits());
        UUID lot = messageDInterface(ici, "ICLSC");
        FaitICLSCPropose ancien = fait(ici, "C-1", lot, LE, LE.minusSeconds(60));
        FaitICLSCPropose recent = fait(ici, "C-2", lot, LE.plusSeconds(1), LE);

        assertThat(depot.proposer(ancien)).isTrue();
        assertThat(depot.proposer(recent)).isTrue();
        assertThat(depot.proposer(fait(ici, "C-1", lot, LE, LE))).as("même clé").isFalse();
        assertThat(issuesEnsemble(() -> depot.proposer(fait(ici, "C-3", lot, LE.plusSeconds(2), LE))))
                .as("ensemble : un seul l'inscrit, sans erreur").containsOnly(true, false).containsOnlyOnce(true);

        assertThat(depot.recents(contexte(ici), true, 10)).extracting(fait -> fait.fait().cle())
                .containsExactly("C-1", "C-2", "C-3");
        FaitICLSCPropose decide = recent.decider(new FaitICLSCPropose.Decision(FaitICLSCPropose.Issue.ACCEPTE,
                "Conforme", "pil.h9", LE));
        depot.decider(decide);
        assertThatThrownBy(() -> depot.decider(decide)).isInstanceOf(DataIntegrityViolationException.class);

        assertThat(depot.parIdentifiant(contexte(ici), recent.identifiant())).contains(decide);
        assertThat(depot.parIdentifiant(contexte(ici), ancien.identifiant())).contains(ancien);
        assertThat(depot.recents(contexte(ici), true, 1)).containsExactly(ancien);
        assertThat(depot.recents(contexte(ici), false, 10)).extracting(fait -> fait.fait().cle())
                .containsExactly("C-3", "C-1", "C-2");
        assertThat(depot.parIdentifiant(contexte(ailleurs), recent.identifiant())).isEmpty();
        assertThat(depot.recents(contexte(ailleurs), false, 10)).isEmpty();
    }

    @Test
    @DisplayName("DCI : les notes non versées, dans l'ordre de leur consignation, avec l'identité de l'usager; une "
            + "note réservée ne revient plus, et ne se réserve qu'une fois")
    default void notesAVerserAuDci() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        SourcesDCI sources = sousLaPortee(SourcesDCI.class, sourcesDCI());
        String nam = namValide();
        IdentifiantUsager usager = usager(ici, "Roy", nam);
        IdentifiantValeur codee = valeurCodee(ici, "type-de-note", "NOTE-SAD");
        IdentifiantValeur sansCode = valeur(ici, "type-de-note");
        UUID premiere = note(ici, usager, codee, LE, null);
        UUID rectificatif = note(ici, usager, sansCode, LE.plusSeconds(60), premiere);

        assertThat(sources.enAttente(ici, 10)).containsExactly(
                new NoteATransmettre(premiere, Optional.empty(), "NOTE-SAD", "Plaie propre", 45, "inf.h9", LE,
                        new NumeroAssuranceMaladie(nam), "Roy", "Louise", LocalDate.of(1940, 2, 1)),
                new NoteATransmettre(rectificatif, Optional.of(premiere), code(sansCode), "Plaie propre", 45,
                        "inf.h9", LE, new NumeroAssuranceMaladie(nam), "Roy", "Louise", LocalDate.of(1940, 2, 1)));
        assertThat(sources.enAttente(ici, 1)).extracting(NoteATransmettre::note).containsExactly(premiere);

        UUID message = messageDInterface(ici, "MDM^T02");
        sources.reserver(ici, premiere, message);
        assertThat(sources.enAttente(ici, 10)).extracting(NoteATransmettre::note).containsExactly(rectificatif);
        assertThatThrownBy(() -> sources.reserver(ici, premiere, message))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(sources.enAttente(ailleurs, 10)).isEmpty();
    }

    private static EvaluationRsipa evaluation(IdentifiantEtablissement ici, String empreinte) {
        return new EvaluationRsipa(UUID.randomUUID(), new IdentifiantUsager(UUID.randomUUID()), ici,
                new ContenuDEvaluationRsipa(LocalDate.of(2026, 11, 3), new ProfilIsoSmaf(7), Optional.empty(), null),
                new EvaluationRsipa.Provenance(new EvaluationRsipa.Origine("export-rsipa.csv", "f".repeat(64), 2, 1),
                        empreinte, "agent.h9", LE));
    }

    private static FormatDImportRsipa format(int version) {
        Map<ChampRsipa, String> colonnes = new EnumMap<>(ChampRsipa.class);
        colonnes.put(ChampRsipa.IDENTIFIANT_SOURCE, "No usager");
        colonnes.put(ChampRsipa.DATE_EVALUATION, "Date OEMC");
        colonnes.put(ChampRsipa.PROFIL_ISO_SMAF, "Profil");
        return new FormatDImportRsipa(version, new FormatDImportRsipa.Structure(EncodageRsipa.UTF_8,
                SeparateurRsipa.POINT_VIRGULE, EcritureDesDatesRsipa.AAAA_MM_JJ, "RSIPA"), colonnes,
                Optional.of(new FormatDImportRsipa.Declaration("Export du " + version, "pil.h9", LE)));
    }

    @Test
    @DisplayName("RSIPA : une même évaluation versée ensemble ne s'inscrit qu'une fois; une même version décrite "
            + "ensemble est refusée aux suivantes comme déjà décrite")
    default void rsipaEnsemble() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        String empreinte = UUID.randomUUID().toString().replace("-", "") + "0".repeat(32);
        List<Object> versees = issuesEnsemble(() -> sous(ici, () -> depotDesEvaluations().verser(List.of(
                evaluation(ici, empreinte)))));
        assertThat(versees).containsOnly(Set.of(), Set.of(empreinte)).containsOnlyOnce(Set.of(empreinte));
        assertThat(sous(ici, () -> depotDesEvaluations().dejaVersees(contexte(ici), List.of(empreinte, "absente"))))
                .containsExactly(empreinte);

        DepotFormatsRsipa formats = sousLaPortee(DepotFormatsRsipa.class, depotDesFormats());
        List<Object> declarees = issuesEnsemble(() -> {
            formats.declarer(contexte(ici), format(1));
            return "décrite";
        });
        assertThat(declarees).containsOnlyOnce("décrite").filteredOn(issue -> !"décrite".equals(issue))
                .allSatisfy(issue -> assertThat(issue).isInstanceOf(RegleMetierViolee.class));
        assertThat(formats.versions(contexte(ici))).containsExactly(format(1));
    }

    @Test
    @DisplayName("échanges : le fil d'une équipe créé ensemble n'existe qu'une fois; un appel rangé ensemble aussi")
    default void echangesEnsemble() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEquipe equipe = equipe(ici);
        DepotEchanges echanges = sousLaPortee(DepotEchanges.class, depotDesEchanges());
        List<Object> crees = issuesEnsemble(() -> {
            Fil fil = Fil.dEquipe(new Fil.Creation(ici, "inf.a", LE, UUID::randomUUID), equipe, "Secteur Nord");
            echanges.creer(fil);
            return fil.identifiant();
        });

        assertThat(crees).allSatisfy(issue -> assertThat(issue).isInstanceOf(UUID.class));
        Fil retenu = echanges.filDEquipe(contexte(ici), equipe).orElseThrow();
        assertThat(crees).contains(retenu.identifiant());
        assertThat(echanges.accuses(contexte(ici), Set.of())).as("aucun fil demandé").isEmpty();
        assertThat(echanges.reactions(contexte(ici), Set.of())).as("aucun fil demandé").isEmpty();
        assertThat(jdbcDeLApplication().queryForObject("select count(*) from fil_d_echange where etablissement = ? "
                + "and equipe_id = ?", Integer.class, ici.code(), dialecte().versBase(equipe.valeur()))).isOne();

        Fil garde = Fil.transverse(new Fil.Creation(ici, "inf.a", LE, UUID::randomUUID), "Garde");
        garde.inviter(new Fil.Invitation("inf.b", RoleDansLeFil.MEMBRE, Optional.empty(), "inf.a"), UUID.randomUUID(),
                LE.plusSeconds(1));
        echanges.creer(garde);
        assertThat(echanges.filsDe(contexte(ici), "inf.a")).as("hors fils d'équipe").extracting(Fil::identifiant)
                .containsExactly(garde.identifiant());
        DepotAppelsDeFil appels = sousLaPortee(DepotAppelsDeFil.class, depotDesAppelsDeFil());
        AppelDeFil appel = AppelDeFil.lancer(new AppelDeFil.Lancement(UUID.randomUUID(), garde.identifiant(), ici,
                "inf.a", LE.plusSeconds(2), false), garde);
        assertThat(issuesEnsemble(() -> {
            appels.enregistrer(appel);
            return "rangé";
        })).containsOnly("rangé");
        assertThat(appels.appelsVivants(contexte(ici), List.of(garde.identifiant()))).hasSize(1);
        assertThat(appels.appel(contexte(ici), appel.identifiant()).orElseThrow().invites())
                .containsExactlyInAnyOrderElementsOf(appel.invites());
    }
}
