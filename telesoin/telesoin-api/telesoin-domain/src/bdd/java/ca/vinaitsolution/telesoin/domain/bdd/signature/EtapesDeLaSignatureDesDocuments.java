package ca.vinaitsolution.telesoin.domain.bdd.signature;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignatureEnConflit;
import ca.vinaitsolution.telesoin.domain.signature.DocumentSignable;
import ca.vinaitsolution.telesoin.domain.signature.DossierDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.Etape;
import ca.vinaitsolution.telesoin.domain.signature.EtatDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.ExigencesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.Intervenant;
import ca.vinaitsolution.telesoin.domain.signature.RegleDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.ReglesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.TypeDeDocument;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Étapes de « Signature, cosignature et approbation des documents cliniques » (US-408, CE-01 à CE-15).
 *
 * <p>Instants fixes : le domaine reçoit le temps, il ne le lit pas.
 */
public class EtapesDeLaSignatureDesDocuments {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final TypeDeDocument PLAN = new TypeDeDocument("version-de-plan");
    private static final Instant LE = Instant.parse("2026-11-19T15:00:00Z");
    private static final String CONTENU = "nature=version-de-plan\ntitre=PTI\n";
    private static final Map<String, Intervenant> PERSONNES = Map.of(
            "inf.tremblay", new Intervenant("inf.tremblay", "Julie Tremblay",
                    List.of(new Intervenant.Role("INTERVENANT", "Intervenant")), Optional.of("Infirmière")),
            "sup.roy", new Intervenant("sup.roy", "Marc Roy", List.of(new Intervenant.Role("INTERVENANT",
                    "Intervenant"), new Intervenant.Role("SUPERVISION", "Supervision clinique")), Optional.empty()),
            "sup.autre", new Intervenant("sup.autre", "Luc Autre",
                    List.of(new Intervenant.Role("SUPERVISION", "Supervision clinique")), Optional.empty()),
            "chef.cote", new Intervenant("chef.cote", "Ève Côté",
                    List.of(new Intervenant.Role("PILOTAGE", "Pilotage clinique")), Optional.empty()));

    private DocumentSignable document;
    private ExigencesDeSignature exigences = ExigencesDeSignature.AUCUNE;
    private DossierDeSignature dossier;
    private final List<RegleDeSignature> versions = new ArrayList<>();
    private RuntimeException refus;

    @Etantdonné("une version de plan rédigée par {string}")
    public void versionRedigee(String auteur) {
        document = new DocumentSignable(new DocumentSignable.Reference(PLAN, UUID.randomUUID() + "-v1"), ICI,
                new IdentifiantUsager(UUID.randomUUID()), auteur, "PTI — version 1", CONTENU);
    }

    @Etantdonné("la règle exige la cosignature par {string}")
    public void cosignature(String role) {
        exigences = new ExigencesDeSignature(true, Optional.of(role), Optional.empty());
    }

    @Etantdonné("la règle exige la cosignature par {string} et l'approbation par {string}")
    public void cosignatureEtApprobation(String role, String approbateur) {
        exigences = new ExigencesDeSignature(true, Optional.of(role), Optional.of(approbateur));
    }

    @Etantdonné("{string} a signé le document")
    public void aSigne(String qui) {
        signe(qui);
        assertThat(refus).isNull();
    }

    @Quand("{string} signe le document")
    public void signe(String qui) {
        tenter(() -> dossier = DossierDeSignature.signer(UUID.randomUUID(), document,
                new DossierDeSignature.RegleAppliquee(1, exigences), PERSONNES.get(qui), LE, UUID.randomUUID()));
    }

    @Etantdonné("{string} a cosigné le document")
    public void aCosigne(String qui) {
        cosigne(qui);
        assertThat(refus).isNull();
    }

    @Quand("{string} cosigne le document")
    public void cosigne(String qui) {
        tenter(() -> dossier = dossier.cosigner(PERSONNES.get(qui), document.empreinte(), LE, UUID.randomUUID()));
    }

    @Quand("{string} cosigne un contenu modifié")
    public void cosigneUnContenuModifie(String qui) {
        tenter(() -> dossier = dossier.cosigner(PERSONNES.get(qui), EmpreinteDuContenu.de(CONTENU + "ajout"), LE,
                UUID.randomUUID()));
    }

    @Quand("{string} approuve le document")
    public void approuve(String qui) {
        tenter(() -> dossier = dossier.approuver(PERSONNES.get(qui), document.empreinte(), LE, UUID.randomUUID()));
    }

    @Quand("{string} refuse la cosignature au motif {string}")
    public void refuse(String qui, String motif) {
        tenter(() -> dossier = dossier.refuser(Etape.COSIGNATURE, PERSONNES.get(qui), document.empreinte(), LE,
                UUID.randomUUID(), motif));
    }

    @Alors("le document est {string}")
    public void estDansLEtat(String etat) {
        assertThat(refus).isNull();
        assertThat(dossier.etat()).isEqualTo(EtatDeSignature.valueOf(etat));
    }

    @Alors("l'empreinte conservée est celle du contenu signé")
    public void empreinte() {
        assertThat(dossier.document().empreinte()).isEqualTo(EmpreinteDuContenu.de(CONTENU));
    }

    @Alors("la signature consigne {string}, la qualité {string}, la profession {string} et l'instant")
    public void signatureConsignee(String nom, String qualite, String profession) {
        ActeDeSignature signature = dossier.actes().get(0);
        assertThat(signature.signataire().nom()).isEqualTo(nom);
        assertThat(signature.signataire().qualite().code()).isEqualTo(qualite);
        assertThat(signature.signataire().profession()).contains(profession);
        assertThat(signature.le()).isEqualTo(LE);
    }

    @Alors("l'étape {string} est ouverte à {string}")
    public void etapeOuverte(String etape, String qui) {
        assertThat(dossier.etapeOuverteA(PERSONNES.get(qui))).contains(Etape.valueOf(etape));
    }

    @Alors("aucune étape n'est ouverte à {string}")
    public void aucuneEtape(String qui) {
        assertThat(dossier.etapeOuverteA(PERSONNES.get(qui))).isEmpty();
    }

    @Alors("le dernier acte est fait au titre de {string}")
    public void dernierActe(String role) {
        assertThat(dossier.dernierActe().signataire().qualite().code()).isEqualTo(role);
    }

    @Alors("l'acte est refusé pour accès")
    public void refusePourAcces() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    @Alors("l'acte est refusé par une règle contenant {string}")
    public void refuseParUneRegle(String texte) {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining(texte);
    }

    @Alors("l'acte est en conflit")
    public void enConflit() {
        assertThat(refus).isInstanceOf(ActeDeSignatureEnConflit.class);
    }

    @Alors("{string} ne peut plus approuver : conflit")
    public void nepeutPlusApprouver(String qui) {
        assertThatThrownBy(() -> dossier.approuver(PERSONNES.get(qui), document.empreinte(), LE, UUID.randomUUID()))
                .isInstanceOf(ActeDeSignatureEnConflit.class);
    }

    @Etantdonné("une version {int} de la règle en vigueur le {string} sans cosignature")
    public void versionSans(int rang, String le) {
        versions.add(version(rang, le, ExigencesDeSignature.AUCUNE));
    }

    @Etantdonné("une version {int} de la règle en vigueur le {string} avec cosignature par {string}")
    public void versionAvec(int rang, String le, String role) {
        versions.add(version(rang, le, new ExigencesDeSignature(true, Optional.of(role), Optional.empty())));
    }

    @Alors("la règle en vigueur le {string} est la version {int}")
    public void enVigueur(String le, int rang) {
        assertThat(ReglesDeSignature.de(ICI, PLAN, versions).enVigueurLe(LocalDate.parse(le)))
                .map(RegleDeSignature::version).contains(rang);
    }

    @Quand("on publie aujourd'hui {string} une règle en vigueur le {string}")
    public void publie(String aujourdHui, String le) {
        tenter(() -> ReglesDeSignature.de(ICI, PLAN, List.of()).publier(UUID.randomUUID(), LocalDate.parse(le),
                ExigencesDeSignature.AUCUNE, new RegleDeSignature.Publication("admin", LE, "Essai"),
                LocalDate.parse(aujourdHui)));
    }

    @Quand("on exige une cosignature par {string} sans exiger la signature")
    public void sansSignature(String role) {
        tenter(() -> new ExigencesDeSignature(false, Optional.of(role), Optional.empty()));
    }

    @Alors("la publication est refusée par une règle contenant {string}")
    public void publicationRefusee(String texte) {
        refuseParUneRegle(texte);
    }

    private RegleDeSignature version(int rang, String le, ExigencesDeSignature exigencesDeLaVersion) {
        return new RegleDeSignature(UUID.randomUUID(), ICI, PLAN, rang, LocalDate.parse(le), exigencesDeLaVersion,
                new RegleDeSignature.Publication("admin", LE, "Essai"));
    }

    private void tenter(Runnable geste) {
        refus = null;
        try {
            geste.run();
        } catch (RegleMetierViolee | AccesRefuse | ActeDeSignatureEnConflit erreur) {
            refus = erreur;
        }
    }
}
