package ca.vinaitsolution.telesoin.domain.bdd.signature;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RefusMotive;
import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignatureEnConflit;
import ca.vinaitsolution.telesoin.domain.signature.Declinaison;
import ca.vinaitsolution.telesoin.domain.signature.DocumentSignable;
import ca.vinaitsolution.telesoin.domain.signature.DossierDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.Etape;
import ca.vinaitsolution.telesoin.domain.signature.EtapeDuCircuit;
import ca.vinaitsolution.telesoin.domain.signature.ExigencesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.GroupeDeSignataires;
import ca.vinaitsolution.telesoin.domain.signature.Intervenant;
import ca.vinaitsolution.telesoin.domain.signature.RegleDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.ReglesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.TypeDeDocument;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/** Étapes de « Circuit de signatures par groupes ordonnés » (US-556, CE-01 à CE-07), sur les objets du domaine. */
public class EtapesDuCircuitDeSignature {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final TypeDeDocument PLAN = new TypeDeDocument("version-de-plan");
    private static final Instant LE = Instant.parse("2026-12-01T15:00:00Z");
    private static final LocalDate AUJOURD_HUI = LocalDate.of(2026, 12, 1);
    private static final String EQUIPE = "7c1e2d3f-4a5b-4c6d-8e7f-9a0b1c2d3e4f";
    private static final Intervenant.Role SUPERVISION = new Intervenant.Role("SUPERVISION", "Supervision clinique");
    private static final Map<String, Intervenant> PERSONNES = Map.of(
            "inf.tremblay", new Intervenant("inf.tremblay", "Julie Tremblay",
                    List.of(new Intervenant.Role("INTERVENANT", "Intervenant")), Optional.empty()),
            "sup.roy", new Intervenant("sup.roy", "Marc Roy", List.of(SUPERVISION), Optional.empty()),
            "sup.leblanc", new Intervenant("sup.leblanc", "Anne Leblanc", List.of(SUPERVISION), Optional.empty()),
            "chef.cote", new Intervenant("chef.cote", "Ève Côté", List.of(), Optional.empty(),
                    List.of(new Intervenant.Equipe(EQUIPE, "Soins à domicile"))));

    private DossierDeSignature dossier;
    private RuntimeException refus;
    private ExigencesDeSignature lue;
    private ReglesDeSignature propres;
    private ReglesDeSignature generales;

    @Etantdonné("un PSI signé par {string} dont le circuit exige {int} cosignatures de {string} puis l'équipe")
    public void signe(String autrice, int nombre, String role) {
        ExigencesDeSignature circuit = new ExigencesDeSignature(true, List.of(
                new EtapeDuCircuit(1, Etape.COSIGNATURE, GroupeDeSignataires.role(role), nombre),
                new EtapeDuCircuit(2, Etape.APPROBATION, GroupeDeSignataires.equipe(EQUIPE), 1)));
        DocumentSignable psi = new DocumentSignable(new DocumentSignable.Reference(PLAN, UUID.randomUUID() + "-v1"),
                ICI, new IdentifiantUsager(UUID.randomUUID()), autrice, "PSI", "contenu", new Declinaison(EQUIPE), false);
        dossier = DossierDeSignature.signer(UUID.randomUUID(), psi, new DossierDeSignature.RegleAppliquee(1, circuit),
                PERSONNES.get(autrice), LE, UUID.randomUUID());
    }

    @Etantdonné("{string} a cosigné le PSI")
    @Quand("{string} cosigne le PSI")
    public void cosigne(String qui) {
        tenter(() -> dossier.cosigner(PERSONNES.get(qui), EmpreinteDuContenu.de("contenu"), LE, UUID.randomUUID()));
    }

    @Quand("{string} approuve le PSI")
    public void approuve(String qui) {
        tenter(() -> dossier.approuver(PERSONNES.get(qui), EmpreinteDuContenu.de("contenu"), LE, UUID.randomUUID()));
    }

    @Quand("{string} refuse d'approuver le PSI au motif {string}")
    public void refuse(String qui, String motif) {
        tenter(() -> dossier.refuser(Etape.APPROBATION, PERSONNES.get(qui), EmpreinteDuContenu.de("contenu"), LE,
                UUID.randomUUID(), motif));
    }

    @Quand("on lit la règle d'avant la matrice : cosignature par {string}, approbation par {string}")
    public void regleClassique(String cosignataire, String approbateur) {
        lue = new ExigencesDeSignature(true, Optional.of(cosignataire), Optional.of(approbateur));
    }

    @Etantdonné("une règle générale en vigueur aujourd'hui et une règle propre au PSI en vigueur dans {int} jours")
    public void deuxRegles(int jours) {
        RegleDeSignature.Publication publication = new RegleDeSignature.Publication("admin", LE, "Matrice");
        generales = ReglesDeSignature.de(ICI, PLAN, List.of(new RegleDeSignature(UUID.randomUUID(), ICI, PLAN, 1,
                AUJOURD_HUI, ExigencesDeSignature.AUCUNE, publication)));
        ReglesDeSignature vides = ReglesDeSignature.de(ICI, PLAN, new Declinaison(EQUIPE), List.of());
        propres = ReglesDeSignature.de(ICI, PLAN, new Declinaison(EQUIPE), List.of(vides.publier(UUID.randomUUID(),
                AUJOURD_HUI.plusDays(jours), ExigencesDeSignature.AUCUNE, publication, AUJOURD_HUI)));
    }

    @Alors("l'étape {int} du PSI a reçu {int} signature sur {int}")
    public void obtenues(int rang, int obtenues, int requises) {
        EtapeDuCircuit etape = dossier.regle().exigences().etapes().get(rang - 1);
        assertThat(dossier.obtenuesA(etape)).isEqualTo(obtenues);
        assertThat(etape.signaturesRequises()).isEqualTo(requises);
        assertThat(dossier.etapeEnCours()).contains(etape);
    }

    @Alors("rien n'est ouvert à {string} sur le PSI")
    public void rienDOuvert(String qui) {
        assertThat(dossier.etapeOuverteA(PERSONNES.get(qui))).isEmpty();
    }

    @Alors("le geste sur le PSI est en conflit")
    public void conflit() {
        assertThat(refus).isInstanceOf(ActeDeSignatureEnConflit.class);
    }

    @Alors("le geste sur le PSI est refusé par la clé {string}")
    public void refusSousCle(String cle) {
        assertThat(((RefusMotive) refus).motif().orElseThrow().cle()).isEqualTo(cle);
    }

    @Alors("le PSI est {string} et ses actes sont aux rangs {string}")
    public void rangs(String etat, String rangs) {
        assertThat(dossier.etat().name()).isEqualTo(etat);
        assertThat(dossier.actes().stream().map(acte -> String.valueOf(dossier.rangDe(acte)))
                .collect(Collectors.joining(", "))).isEqualTo(rangs);
    }

    @Alors("le PSI est {string} et aucune étape n'y est ouverte")
    public void interrompu(String etat) {
        assertThat(dossier.etat().name()).isEqualTo(etat);
        assertThat(dossier.etapeEnCours()).isEmpty();
    }

    @Alors("son circuit est {string}")
    public void circuit(String attendu) {
        assertThat(lue.etapes().stream().map(etape -> etape.rang() + ":" + etape.nature() + ":"
                + etape.groupe().code() + ":" + etape.signaturesRequises()).collect(Collectors.joining(", ")))
                .isEqualTo(attendu);
    }

    @Alors("la règle applicable aujourd'hui est {string}")
    public void aujourdHui(String laquelle) {
        assertThat(nature(ReglesDeSignature.applicable(propres, generales, AUJOURD_HUI))).isEqualTo(laquelle);
    }

    @Alors("la règle applicable dans {int} jours est {string}")
    public void plusTard(int jours, String laquelle) {
        assertThat(nature(ReglesDeSignature.applicable(propres, generales, AUJOURD_HUI.plusDays(jours))))
                .isEqualTo(laquelle);
    }

    private static String nature(Optional<RegleDeSignature> regle) {
        return regle.orElseThrow().declinaison().estGenerale() ? "générale" : "propre";
    }

    private void tenter(Supplier<DossierDeSignature> geste) {
        refus = null;
        try {
            dossier = geste.get();
        } catch (RuntimeException refuse) {
            refus = refuse;
        }
    }
}
