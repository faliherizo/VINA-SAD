package ca.vinaitsolution.telesoin.domain.bdd.partenaire;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partenaire.AccesAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.InscriptionAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.PartenaireAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.PlanVise;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires.Avancement;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires.ElementDuContenu;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires.Porteurs;
import ca.vinaitsolution.telesoin.domain.partenaire.PorteeDeLaLecture;
import ca.vinaitsolution.telesoin.domain.partenaire.RetraitAuPlan;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Étapes de « PSI — accès en lecture seule des partenaires nommés au plan » (US-562, CE-01 à CE-10). Identifiants fixes :
 * le domaine n'en tire aucun.
 */
public class EtapesDesPartenairesAuPlan {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-GIM");
    private static final IdentifiantUsager LOUISE = new IdentifiantUsager(new UUID(562, 1));
    private static final PlanVise PSI = new PlanVise(new UUID(562, 2), LOUISE);
    private static final UUID EESAD = new UUID(562, 3);
    private static final String NOM_DE_L_EESAD = "EÉSAD de la Côte";
    private static final LocalDate AUJOURDHUI = LocalDate.of(2027, 3, 10);
    private static final Instant MAINTENANT = Instant.parse("2027-03-10T15:00:00Z");
    private static final InscriptionAuPlan EQUIPE = new InscriptionAuPlan("inf.gagnon", MAINTENANT);

    private List<ElementDuContenu> elements;
    private PartenaireAuPlan nomination;
    private AccesAuPlan acces;
    private boolean typeMontreLePlanComplet;
    private boolean usagerAdmetLePartage = true;
    private RegleMetierViolee refus;

    @Etantdonné("le PSI de Louise où l'EÉSAD de la Côte porte « Hygiène assurée » et la Popote roulante « Repas livrés »")
    public void psi() {
        elements = List.of(element("Hygiène assurée", NOM_DE_L_EESAD), element("Repas livrés", "Popote roulante"));
    }

    @Etantdonné("l'EÉSAD de la Côte nommée au plan, rôle {string}")
    public void nommee(String role) {
        nommer(role, Optional.empty());
    }

    @Etantdonné("l'EÉSAD de la Côte nommée au plan, rôle {string}, personne-ressource {string}")
    public void nommeeAvecPersonne(String role, String compte) {
        nommer(role, Optional.of(compte));
    }

    @Etantdonné("le type de l'EÉSAD montre le plan complet")
    public void planCompletMontre() {
        typeMontreLePlanComplet = true;
    }

    @Etantdonné("l'EÉSAD retirée du plan : {string}")
    public void retiree(String motif) {
        nomination = nomination.retirer(new RetraitAuPlan("inf.gagnon", MAINTENANT, motif));
    }

    @Quand("l'EÉSAD de la Côte est nommée au plan sans rôle")
    public void sansRole() {
        tenter(() -> nommer(" ", Optional.empty()));
    }

    @Quand("l'équipe ouvre le plan à l'EÉSAD, portée {string}, jusqu'au {string}")
    public void ouvrir(String portee, String jusquAu) {
        tenter(() -> acces = AccesAuPlan.accorder(new UUID(562, 9), nomination,
                new AccesAuPlan.Lecture(PorteeDeLaLecture.valueOf(portee), LocalDate.parse(jusquAu)), EQUIPE,
                AUJOURDHUI));
    }

    @Quand("l'équipe retire l'accès : {string}")
    public void retirer(String motif) {
        tenter(() -> acces = acces.retirer(new RetraitAuPlan("inf.gagnon", MAINTENANT, motif)));
    }

    @Quand("Louise n'admet plus le partage avec les partenaires")
    public void consentementRetire() {
        usagerAdmetLePartage = false;
    }

    @Alors("l'EÉSAD lit, le {string}, les éléments {string}")
    public void lit(String jour, String objectifs) {
        assertThat(acces.lisiblePar(nomination, "eesad.julie", LocalDate.parse(jour), usagerAdmetLePartage)).isTrue();
        assertThat(acces.elementsLisibles(elements, NOM_DE_L_EESAD, typeMontreLePlanComplet).stream()
                .map(ElementDuContenu::objectif).collect(Collectors.joining(", "))).isEqualTo(objectifs);
    }

    @Alors("l'EÉSAD ne lit rien le {string}")
    public void neLitRien(String jour) {
        assertThat(acces.lisiblePar(nomination, "eesad.julie", LocalDate.parse(jour), usagerAdmetLePartage)).isFalse();
    }

    @Alors("le compte {string} de l'EÉSAD ne lit rien le {string}")
    public void compteNeLitRien(String compte, String jour) {
        assertThat(acces.lisiblePar(nomination, compte, LocalDate.parse(jour), usagerAdmetLePartage)).isFalse();
    }

    @Alors("le compte {string} de l'EÉSAD lit le plan le {string}")
    public void compteLit(String compte, String jour) {
        assertThat(acces.lisiblePar(nomination, compte, LocalDate.parse(jour), usagerAdmetLePartage)).isTrue();
    }

    @Alors("l'accès est {string} le {string}")
    public void etat(String etat, String jour) {
        assertThat(acces.etatAu(LocalDate.parse(jour)).name()).isEqualTo(etat);
    }

    @Alors("le geste est refusé : {string}")
    public void refuse(String message) {
        assertThat(refus).isNotNull();
        assertThat(refus.getMessage()).isEqualTo(message);
    }

    private void nommer(String role, Optional<String> personne) {
        nomination = new PartenaireAuPlan(new UUID(562, 8), ICI, PSI, new PartenaireAuPlan.Engagement(EESAD, role,
                personne), EQUIPE, Optional.empty());
    }

    private void tenter(Runnable geste) {
        try {
            geste.run();
            refus = null;
        } catch (RegleMetierViolee refuse) {
            refus = refuse;
        }
    }

    private static ElementDuContenu element(String objectif, String partenaire) {
        return new ElementDuContenu(UUID.nameUUIDFromBytes(objectif.getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                "Maintien à domicile", objectif, "Visites hebdomadaires",
                new Porteurs(List.of("Partenaire : " + partenaire), List.of(partenaire)),
                new Avancement(Optional.of(LocalDate.of(2027, 6, 1)), "Actif", Optional.empty()));
    }
}
