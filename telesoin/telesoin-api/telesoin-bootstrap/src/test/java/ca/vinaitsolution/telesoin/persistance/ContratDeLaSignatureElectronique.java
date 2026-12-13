package ca.vinaitsolution.telesoin.persistance;

import static ca.vinaitsolution.telesoin.persistance.DocumentationCliniqueDuContratJpa.a;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RefusMotive;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignatureEnConflit;
import ca.vinaitsolution.telesoin.domain.signature.Declinaison;
import ca.vinaitsolution.telesoin.domain.signature.DepotDossiersDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DepotEvenementsDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DepotReglesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DepotSceauxDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.DepotSignaturesPersonnelles;
import ca.vinaitsolution.telesoin.domain.signature.DocumentSignable;
import ca.vinaitsolution.telesoin.domain.signature.DossierDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.EnveloppeDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.Etape;
import ca.vinaitsolution.telesoin.domain.signature.EtapeDuCircuit;
import ca.vinaitsolution.telesoin.domain.signature.EtatDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.EvenementDeSignatureRecu;
import ca.vinaitsolution.telesoin.domain.signature.ExigencesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.GroupeDeSignataires;
import ca.vinaitsolution.telesoin.domain.signature.Intervenant;
import ca.vinaitsolution.telesoin.domain.signature.IssueDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.NiveauDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.PreuveDAuthentification;
import ca.vinaitsolution.telesoin.domain.signature.PreuveDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.RegleDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.ReglesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import ca.vinaitsolution.telesoin.domain.signature.SignaturePersonnelleEnCours;
import ca.vinaitsolution.telesoin.domain.signature.TypeDeDocument;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat des ports de la signature électronique portés en JPA au lot h-3 (critère 4.8; ADR-0041, ADR-0093, ADR-0126,
 * ADR-0173; US-609-h3, ADR-0229), joué sur chaque SGBD : règles déclinées et leurs étapes, dossiers et leurs actes,
 * file d'attente, sceaux, signatures personnelles et leurs preuves, événements reçus; les concurrences refusées par
 * les clés restent des refus métier; rien ne franchit l'établissement. Seules la recherche d'une signature par son
 * enveloppe et la consignation d'un événement reçu précèdent l'établissement : elles s'appellent hors portée, comme le
 * webhook qui les sert.
 */
public interface ContratDeLaSignatureElectronique extends DossierUsagerDuContratJpa {

    TypeDeDocument PLAN = new TypeDeDocument("version-de-plan");
    LocalDate JOUR = LocalDate.of(2026, 12, 1);
    String SOINS = "6b0d2f4c-0e1a-4b2c-9d3e-4f5a6b7c8d9e";
    Intervenant AUTRICE = new Intervenant("inf.contrat", "Julie Contrat",
            List.of(new Intervenant.Role("INTERVENANT", "Intervenant")), Optional.of("Infirmière"));
    Intervenant ROY = new Intervenant("sup.roy", "Marc Roy",
            List.of(new Intervenant.Role("SUPERVISION", "Supervision")), Optional.empty());
    Intervenant LEBLANC = new Intervenant("sup.leblanc", "Anne Leblanc",
            List.of(new Intervenant.Role("SUPERVISION", "Supervision")), Optional.empty());
    Intervenant COTE = new Intervenant("chef.cote", "Ève Côté", List.of(), Optional.empty(),
            List.of(new Intervenant.Equipe(SOINS, "Soins à domicile")));
    EmpreinteDuContenu EMPREINTE = EmpreinteDuContenu.de("contenu");

    DepotReglesDeSignature depotDesRegles();

    DepotDossiersDeSignature depotDesDossiers();

    DepotSceauxDeSignature depotDesSceaux();

    DepotSignaturesPersonnelles depotDesSignaturesPersonnelles();

    DepotEvenementsDeSignature depotDesEvenements();

    private DepotReglesDeSignature regles() {
        return sousLaPortee(DepotReglesDeSignature.class, depotDesRegles());
    }

    private DepotDossiersDeSignature dossiers() {
        return sousLaPortee(DepotDossiersDeSignature.class, depotDesDossiers());
    }

    private DepotSceauxDeSignature sceaux() {
        return sousLaPortee(DepotSceauxDeSignature.class, depotDesSceaux());
    }

    private DepotSignaturesPersonnelles personnelles() {
        return sousLaPortee(DepotSignaturesPersonnelles.class, depotDesSignaturesPersonnelles());
    }

    private static ExigencesDeSignature circuit() {
        return new ExigencesDeSignature(true, List.of(
                new EtapeDuCircuit(1, Etape.COSIGNATURE, GroupeDeSignataires.role("SUPERVISION"), 2),
                new EtapeDuCircuit(2, Etape.APPROBATION, GroupeDeSignataires.equipe(SOINS), 1)));
    }

    private DossierDeSignature ouvert(IdentifiantEtablissement ici, ExigencesDeSignature exigences) {
        DocumentSignable document = new DocumentSignable(new DocumentSignable.Reference(PLAN,
                UUID.randomUUID() + "-v1"), ici, new IdentifiantUsager(UUID.randomUUID()), AUTRICE.identifiant(),
                "PSI", "contenu", new Declinaison(SOINS), false);
        DossierDeSignature signe = DossierDeSignature.signer(UUID.randomUUID(), document,
                new DossierDeSignature.RegleAppliquee(1, exigences), AUTRICE, a(0), UUID.randomUUID());
        dossiers().ouvrir(signe);
        return signe;
    }

    @Test
    @DisplayName("règles : une version déclinée se relit avec ses étapes, dans sa seule case; même rang : refusé")
    default void reglesDeSignature() {
        IdentifiantEtablissement ici = etablissementNeuf();
        Declinaison psi = new Declinaison(UUID.randomUUID().toString());
        ReglesDeSignature vierges = regles().regles(ici, PLAN, psi);
        RegleDeSignature premiere = vierges.publier(UUID.randomUUID(), JOUR, circuit(),
                new RegleDeSignature.Publication("admin.contrat", a(0), "Matrice PSI"), JOUR);
        regles().publier(premiere);
        RegleDeSignature seconde = regles().regles(ici, PLAN, psi).publier(UUID.randomUUID(), JOUR.plusDays(1),
                ExigencesDeSignature.AUCUNE, new RegleDeSignature.Publication("admin.contrat", a(1), "Allégée"), JOUR);
        regles().publier(seconde);

        assertThat(regles().regles(ici, PLAN, psi).versions()).containsExactly(premiere, seconde);
        assertThat(regles().regles(ici, PLAN).versions()).as("la règle générale reste vide").isEmpty();
        RegleDeSignature concurrente = vierges.publier(UUID.randomUUID(), JOUR, ExigencesDeSignature.AUCUNE,
                new RegleDeSignature.Publication("admin.b", a(2), "Autre"), JOUR);
        assertThatThrownBy(() -> regles().publier(concurrente)).isInstanceOf(RegleMetierViolee.class)
                .satisfies(refus -> assertThat(((RefusMotive) refus).motif().orElseThrow().cle())
                        .isEqualTo("refus.infrastructure.signature.circuit.publication-concurrente"));
        assertThat(regles().regles(etablissementNeuf(), PLAN, psi).versions()).isEmpty();
    }

    @Test
    @DisplayName("dossiers : le circuit figé et les actes se relisent; en file tant qu'une étape reste à faire")
    default void parcoursDUnDossier() {
        IdentifiantEtablissement ici = etablissementNeuf();
        DossierDeSignature signe = ouvert(ici, circuit());
        dossiers().consigner(signe.cosigner(ROY, EMPREINTE, a(1), UUID.randomUUID()));

        DossierDeSignature relu = dossiers().dossier(ici, signe.document().reference()).orElseThrow();
        assertThat(relu.document()).isEqualTo(signe.document());
        assertThat(relu.regle()).isEqualTo(signe.regle());
        assertThat(relu.etat()).isEqualTo(EtatDeSignature.EN_ATTENTE_DE_COSIGNATURE);
        assertThat(dossiers().enAttente(ici)).extracting(dossier -> dossier.document().identifiant())
                .containsExactly(signe.document().identifiant());

        DossierDeSignature cosigne = relu.cosigner(LEBLANC, EMPREINTE, a(2), UUID.randomUUID());
        dossiers().consigner(cosigne);
        assertThat(dossiers().enAttente(ici)).as("l'approbation reste à donner").hasSize(1);
        DossierDeSignature approuve = cosigne.approuver(COTE, EMPREINTE, a(3), UUID.randomUUID());
        dossiers().consigner(approuve);

        DossierDeSignature complet = dossiers().dossier(ici, signe.document().reference()).orElseThrow();
        assertThat(complet.etat()).isEqualTo(EtatDeSignature.SIGNE);
        assertThat(complet.actes()).isEqualTo(approuve.actes());
        assertThat(dossiers().enAttente(ici)).isEmpty();
        assertThat(dossiers().dossier(ici, new DocumentSignable.Reference(PLAN, UUID.randomUUID() + "-v1"))).isEmpty();
    }

    @Test
    @DisplayName("file : un refus la fait quitter; un dossier sans exigence n'y entre pas")
    default void fileDAttente() {
        IdentifiantEtablissement ici = etablissementNeuf();
        ouvert(ici, ExigencesDeSignature.AUCUNE);
        DossierDeSignature attendu = ouvert(ici, new ExigencesDeSignature(true, Optional.empty(),
                Optional.of("PILOTAGE")));
        assertThat(dossiers().enAttente(ici)).hasSize(1);

        dossiers().consigner(attendu.refuser(Etape.APPROBATION, new Intervenant("chef.pg", "Ève PG",
                        List.of(new Intervenant.Role("PILOTAGE", "Pilotage")), Optional.empty()), EMPREINTE, a(1),
                UUID.randomUUID(), "Hors programme"));
        assertThat(dossiers().enAttente(ici)).isEmpty();
        assertThat(dossiers().dossier(ici, attendu.document().reference()).orElseThrow().dernierActe().motif())
                .contains("Hors programme");
    }

    @Test
    @DisplayName("concurrence : une seconde ouverture, ou deux décisions au même ordre, sont en conflit")
    default void concurrenceDesActes() {
        IdentifiantEtablissement ici = etablissementNeuf();
        DossierDeSignature signe = ouvert(ici, circuit());
        assertThatThrownBy(() -> dossiers().ouvrir(signe)).isInstanceOf(ActeDeSignatureEnConflit.class);
        dossiers().consigner(signe.cosigner(ROY, EMPREINTE, a(1), UUID.randomUUID()));
        assertThatThrownBy(() -> dossiers().consigner(signe.cosigner(LEBLANC, EMPREINTE, a(1), UUID.randomUUID())))
                .isInstanceOf(ActeDeSignatureEnConflit.class);
        assertThat(dossiers().dossier(ici, signe.document().reference()).orElseThrow().actes()).hasSize(2);
    }

    @Test
    @DisplayName("sceaux : celui de chaque acte se relit tel qu'écrit, par acte")
    default void sceauxDesActes() {
        IdentifiantEtablissement ici = etablissementNeuf();
        DossierDeSignature signe = ouvert(ici, circuit());
        SceauElectronique cms = new SceauElectronique("vinasign", signe.document().empreinte(), Optional.of("MIAGCSqG"),
                true, a(0));
        sceaux().apposer(signe, cms);
        DossierDeSignature cosigne = signe.cosigner(ROY, EMPREINTE, a(1), UUID.randomUUID());
        dossiers().consigner(cosigne);
        SceauElectronique interne = new SceauElectronique("interne", signe.document().empreinte(), Optional.empty(),
                false, a(1));
        sceaux().apposer(cosigne, interne);

        assertThat(sceaux().sceaux(ici, signe.document().identifiant())).containsExactlyInAnyOrderEntriesOf(Map.of(
                signe.dernierActe().identifiant(), cms, cosigne.dernierActe().identifiant(), interne));
        assertThat(sceaux().sceaux(ici, UUID.randomUUID())).isEmpty();
    }

    private static SignaturePersonnelleEnCours.Demande demande(DossierDeSignature dossier, String intervenant) {
        return new SignaturePersonnelleEnCours.Demande(dossier.document().reference(), Etape.SIGNATURE, EMPREINTE,
                intervenant, NiveauDeSignature.RENFORCE, new PreuveDAuthentification(a(-1), Set.of("otp", "pwd")));
    }

    private static SignaturePersonnelleEnCours enCours(DossierDeSignature dossier, String enveloppe,
                                                       String intervenant, int minutes) {
        return new SignaturePersonnelleEnCours(new EnveloppeDeSignature(enveloppe), "vinasign",
                dossier.document().etablissement(), dossier.document().usager(), demande(dossier, intervenant),
                SignaturePersonnelleEnCours.Etat.EN_COURS, a(minutes), Optional.empty());
    }

    private SignaturePersonnelleEnCours ouverte(DossierDeSignature dossier, String intervenant, int minutes) {
        SignaturePersonnelleEnCours signature = enCours(dossier, UUID.randomUUID().toString(), intervenant, minutes);
        personnelles().ouvrir(signature);
        return signature;
    }

    @Test
    @DisplayName("signatures personnelles : ouvertes, changées, closes; la dernière de la personne; preuves par acte")
    default void signaturesPersonnelles() {
        IdentifiantEtablissement ici = etablissementNeuf();
        DossierDeSignature dossier = ouvert(ici, circuit());
        SignaturePersonnelleEnCours premiere = ouverte(dossier, AUTRICE.identifiant(), 1);
        SignaturePersonnelleEnCours seconde = ouverte(dossier, AUTRICE.identifiant(), 2);
        ouverte(dossier, "sup.roy", 3);

        assertThat(personnelles().signature(ici, premiere.enveloppe())).contains(premiere);
        assertThat(depotDesSignaturesPersonnelles().parEnveloppe(seconde.enveloppe())).as("hors portée, par le webhook")
                .contains(seconde);
        assertThat(personnelles().derniere(ici, dossier.document().reference(), AUTRICE.identifiant()))
                .contains(seconde);
        assertThat(personnelles().derniere(ici, dossier.document().reference(), "personne")).isEmpty();

        SignaturePersonnelleEnCours signee = seconde.selon(IssueDeSignaturePersonnelle.Statut.SIGNEE, a(4));
        personnelles().changer(signee);
        SignaturePersonnelleEnCours conclue = signee.conclue(a(5));
        personnelles().changer(conclue);
        assertThat(personnelles().signature(ici, seconde.enveloppe())).contains(conclue);
        personnelles().changer(enCours(dossier, "inconnue-" + UUID.randomUUID(), "x", 6));
        assertThat(depotDesSignaturesPersonnelles().parEnveloppe(new EnveloppeDeSignature("absente-" + UUID.randomUUID()))).isEmpty();

        PreuveDeSignaturePersonnelle preuve = new PreuveDeSignaturePersonnelle("vinasign", seconde.enveloppe(),
                "signataire-vinasign", NiveauDeSignature.RENFORCE, new PreuveDAuthentification(a(-1),
                Set.of("otp", "pwd")), a(4));
        personnelles().conserver(dossier, preuve);
        assertThat(personnelles().preuves(ici, dossier.document().identifiant()))
                .containsExactlyEntriesOf(Map.of(dossier.dernierActe().identifiant(), preuve));
        assertThat(personnelles().preuves(ici, UUID.randomUUID())).isEmpty();
    }

    @Test
    @DisplayName("événements reçus : le premier est consigné, sa répétition ne l'est pas (idempotence)")
    default void evenementsRecus() {
        IdentifiantEtablissement ici = etablissementNeuf();
        String identifiant = UUID.randomUUID().toString();
        EvenementDeSignatureRecu evenement = new EvenementDeSignatureRecu("vinasign", identifiant, "signer.signed",
                new EnveloppeDeSignature(UUID.randomUUID().toString()),
                Optional.of(IssueDeSignaturePersonnelle.Statut.SIGNEE), a(0));
        EvenementDeSignatureRecu inconnu = new EvenementDeSignatureRecu("vinasign", UUID.randomUUID().toString(),
                "signer.viewed", new EnveloppeDeSignature(UUID.randomUUID().toString()), Optional.empty(), a(1));

        assertThat(depotDesEvenements().consigner(evenement, Optional.of(ici))).isTrue();
        assertThat(depotDesEvenements().consigner(evenement, Optional.of(ici))).isFalse();
        assertThat(depotDesEvenements().consigner(inconnu, Optional.empty())).isTrue();
        assertThat(lignesDEvenement(identifiant)).isOne();
    }

    private long lignesDEvenement(String identifiant) {
        Long compte = jdbcDeLApplication().queryForObject("select count(*) from evenement_de_signature_recu "
                + "where fournisseur = 'vinasign' and identifiant = ?", Long.class, identifiant);
        return compte == null ? 0 : compte;
    }

    @Test
    @DisplayName("rien de la signature ne franchit l'établissement, même en nommant le document ou l'enveloppe")
    default void rienNeFranchitLEtablissementDeLaSignature() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DossierDeSignature dossier = ouvert(ici, circuit());
        sceaux().apposer(dossier, new SceauElectronique("interne", dossier.document().empreinte(), Optional.empty(),
                false, a(0)));
        SignaturePersonnelleEnCours signature = ouverte(dossier, AUTRICE.identifiant(), 1);
        personnelles().conserver(dossier, new PreuveDeSignaturePersonnelle("vinasign", signature.enveloppe(),
                "signataire", NiveauDeSignature.SIMPLE, new PreuveDAuthentification(a(0), Set.of()), a(1)));
        regles().publier(regles().regles(ici, PLAN).publier(UUID.randomUUID(), JOUR, circuit(),
                new RegleDeSignature.Publication("admin.contrat", a(0), "Générale"), JOUR));

        assertThat(dossiers().dossier(ailleurs, dossier.document().reference())).isEmpty();
        assertThat(dossiers().enAttente(ailleurs)).isEmpty();
        assertThat(sceaux().sceaux(ailleurs, dossier.document().identifiant())).isEmpty();
        assertThat(personnelles().signature(ailleurs, signature.enveloppe())).isEmpty();
        assertThat(personnelles().derniere(ailleurs, dossier.document().reference(), AUTRICE.identifiant())).isEmpty();
        assertThat(personnelles().preuves(ailleurs, dossier.document().identifiant())).isEmpty();
        assertThat(regles().regles(ailleurs, PLAN).versions()).isEmpty();
    }
}
