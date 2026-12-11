package ca.vinaitsolution.telesoin.application.bdd.analytique;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.analytique.ConstruireDesRapportsAnalytiques;
import ca.vinaitsolution.telesoin.application.analytique.DoublesAnalytiques;
import ca.vinaitsolution.telesoin.application.analytique.ForerUneTuile;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.rapport.ForerUnIndicateur;
import ca.vinaitsolution.telesoin.application.rapport.OffreDesRapports;
import ca.vinaitsolution.telesoin.domain.analytique.ActivationAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.MesureDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.PageDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.PointAForer;
import ca.vinaitsolution.telesoin.domain.analytique.RegroupementDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.TypeDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.ValeurDeFiltre;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.rapport.CatalogueDesDetails;
import ca.vinaitsolution.telesoin.domain.rapport.DetailOffert;
import ca.vinaitsolution.telesoin.domain.rapport.DetailsDesRapports;
import ca.vinaitsolution.telesoin.domain.rapport.LigneDeDetail;
import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import ca.vinaitsolution.telesoin.domain.rapport.SourceDuDetail;
import ca.vinaitsolution.telesoin.domain.rapport.TypeRapport;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Étapes de « Détail des indicateurs des rapports et des tuiles » (US-618, CE-01 à CE-07), sur les cas d'utilisation
 * et des doubles en mémoire (ADR-0220). La source en mémoire applique la portée reçue, comme le font les sources JDBC.
 */
public class EtapesDuDetailDesIndicateurs {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-CN");
    private static final Instant MAINTENANT = Instant.parse("2026-12-11T15:00:00Z");
    private static final PortefeuilleRapport PERIODE = PortefeuilleRapport.derniersJours(30, MAINTENANT);
    private static final IdentifiantEquipe EST = new IdentifiantEquipe(UUID.fromString("00000000-0000-4000-8000-0000000006e1"));
    private static final IdentifiantEquipe SUD = new IdentifiantEquipe(UUID.fromString("00000000-0000-4000-8000-0000000006e2"));
    private static final String ALERTES = "telesurveillance.alertes.consulter";
    private static final List<String> PILOTAGE = List.of("rapports.detail.consulter", ALERTES,
            "objets-connectes.parc.consulter", "plateforme.journal.consulter");

    private final DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final SourceEnMemoire alertes = new SourceEnMemoire(DetailsDesRapports.ALERTES);
    private final SourceEnMemoire parc = new SourceEnMemoire(DetailsDesRapports.PARC);
    private final ForerUnIndicateur forer = new ForerUnIndicateur(new CatalogueDesDetails(List.of(alertes, parc)),
            organisation, usagers, new OffreDesRapports((contexte, module) -> true, (contexte, offre) -> true));

    private final DoublesAnalytiques.Lecteur lecteur = new DoublesAnalytiques.Lecteur();
    private final DoublesAnalytiques.Activations activations = new DoublesAnalytiques.Activations();
    private final ForerUneTuile tuiles = new ForerUneTuile(lecteur, activations);
    private DefinitionDeGraphique tuile;

    private ForerUnIndicateur.VueDuDetail vue;
    private IdentifiantUsager louise;
    private RuntimeException refus;

    private static ContexteAutorisation pilote(List<String> permissions) {
        return new ContexteAutorisation("pilote", ICI, Set.of(), Set.of(Role.ROLE_TS_PILOTAGE), Set.copyOf(permissions));
    }

    private IdentifiantUsager inscrire(String nom, String prenom, String nam) {
        Usager usager = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie(nam), nom, prenom,
                LocalDate.of(1948, 3, 12), "418-555-0100", null), SourceUsager.SAISIE_MANUELLE, MAINTENANT, "agent");
        usagers.enregistrer(usager);
        return usager.identifiant();
    }

    private void tenter(Runnable geste) {
        try {
            geste.run();
        } catch (RuntimeException leve) {
            refus = leve;
        }
    }

    @Etantdonné("une alerte urgente de Louise dans l'équipe Est et une de Paul dans l'équipe Sud")
    public void deuxAlertes() {
        organisation.enregistrerEquipe(Equipe.constituer(EST, ICI, "CLSC-EST", "Soutien Est", Set.of("pilote")));
        organisation.enregistrerEquipe(Equipe.constituer(SUD, ICI, "CLSC-SUD", "Soutien Sud", Set.of("voisine")));
        louise = inscrire("Tremblay", "Louise", "TREL48031212");
        IdentifiantUsager paul = inscrire("Gagnon", "Paul", "GAGP48031212");
        alertes.lignes.add(new LigneDeDetail("a-1", louise, EST, List.of("2026-12-01T10:00:00Z", "OUVERTE", "", "",
                "false")));
        alertes.lignes.add(new LigneDeDetail("a-2", paul, SUD, List.of("2026-12-02T10:00:00Z", "OUVERTE", "", "",
                "false")));
    }

    @Quand("une pilote limitée à l'équipe Est ouvre le détail des alertes {string}")
    public void piloteLimitee(String niveau) {
        ContexteAutorisation limitee = pilote(PILOTAGE).avecPortee(Set.of(ALERTES));
        tenter(() -> vue = forer.detail(limitee, TypeRapport.ALERTES, PERIODE, Map.of("niveau", niveau)));
    }

    @Quand("une pilote sans le droit des alertes ouvre le détail des alertes {string}")
    public void sansDroit(String niveau) {
        ContexteAutorisation sans = pilote(PILOTAGE.stream().filter(droit -> !droit.equals(ALERTES)).toList());
        tenter(() -> forer.detail(sans, TypeRapport.ALERTES, PERIODE, Map.of("niveau", niveau)));
    }

    @Alors("le détail montre seulement {string} avec le lien vers son dossier")
    public void seulement(String nom) {
        assertThat(alertes.portee.limiteeAuxEquipes()).isTrue();
        assertThat(vue.elements()).singleElement().satisfies(element -> {
            assertThat(element.cellules().getFirst()).isEqualTo(nom);
            assertThat(element.lien()).isEqualTo("/usagers/" + louise);
        });
    }

    @Alors("aucune source de détail n'a été lue")
    public void aucuneSource() {
        assertThat(alertes.appels).isZero();
    }

    @Etantdonné("un oxymètre {string} attribué au parc")
    public void oxymetre(String numero) {
        parc.lignes.add(LigneDeDetail.anonyme(numero, List.of(numero, "Oxy 3", "2026-01-01T00:00:00Z", "true", "0")));
    }

    @Quand("la pilote ouvre le détail du parc {string} {string}")
    public void detailDuParc(String famille, String etat) {
        tenter(() -> vue = forer.detail(pilote(PILOTAGE), TypeRapport.PARC, PERIODE, Map.of("famille", famille,
                "etat", etat)));
    }

    @Alors("le détail montre l'appareil {string} sans colonne usager ni lien")
    public void appareil(String numero) {
        assertThat(vue.colonnes()).extracting(ForerUnIndicateur.VueColonne::nom).doesNotContain("usager", "equipe");
        assertThat(vue.elements()).singleElement().satisfies(element -> {
            assertThat(element.cellules().getFirst()).isEqualTo(numero);
            assertThat(element.lien()).isNull();
        });
    }

    @Quand("la pilote ouvre le détail du rapport d'utilisation")
    public void utilisation() {
        tenter(() -> forer.detail(pilote(PILOTAGE), TypeRapport.UTILISATION, PERIODE, Map.of("acte", "CONSULTER",
                "clinique", "true")));
    }

    @Alors("le détail est refusé en disant {string}")
    public void refuse(String texte) {
        assertThat(refus).isNotNull().hasMessageContaining(texte);
    }

    @Etantdonné("une tuile des demandes par {string} sur un établissement dont les tableaux de bord sont ouverts")
    public void tuileOuverte(String colonne) {
        activations.parEtablissement.put(ICI, new ActivationAnalytique(false, false, true));
        tuile = new DefinitionDeGraphique("demandes", TypeDeGraphique.ANNEAU, MesureDeGraphique.compte(),
                RegroupementDeGraphique.parValeur(colonne), List.of());
    }

    @Quand("le pilote ouvre le détail du groupe {string}")
    public void groupe(String etiquette) {
        tenter(() -> tuiles.detail(pilote(List.of("rapports.analytique.construire")), tuile,
                new PointAForer(etiquette, false, false)));
    }

    @Quand("le pilote ouvre le détail de la part « autres »")
    public void autres() {
        tenter(() -> tuiles.detail(pilote(List.of("rapports.analytique.construire")), tuile,
                new PointAForer("autres", false, true)));
    }

    @Quand("une intervenante ouvre le détail du groupe {string}")
    public void intervenante(String etiquette) {
        ContexteAutorisation lea = new ContexteAutorisation("lea", ICI, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT),
                Set.of());
        tenter(() -> tuiles.detail(lea, tuile, new PointAForer(etiquette, false, false)));
    }

    @Alors("la vue {string} est lue dans l'établissement du pilote, filtrée sur {string} égal à {string}")
    public void vueLue(String nom, String colonne, String valeur) {
        assertThat(refus).isNull();
        assertThat(lecteur.etablissement).isEqualTo(ICI);
        assertThat(lecteur.page).isEqualTo(PageDeLecture.premieres(ConstruireDesRapportsAnalytiques.APERCU));
        assertThat(lecteur.derniere.vue().nom()).isEqualTo(nom);
        assertThat(lecteur.derniere.filtres()).singleElement().satisfies(filtre -> {
            assertThat(filtre.colonne().nom()).isEqualTo(colonne);
            assertThat(filtre.valeur()).isEqualTo(new ValeurDeFiltre.Texte(valeur));
        });
    }

    @Alors("aucune ligne de la vue n'a été lue")
    public void rienLu() {
        assertThat(lecteur.derniere).isNull();
    }

    /** Source de détail en mémoire : comme une source JDBC, elle ne rend que les lignes couvertes par la portée. */
    private static final class SourceEnMemoire implements SourceDuDetail {

        private final DetailOffert offert;
        private final List<LigneDeDetail> lignes = new ArrayList<>();
        private PorteeDeLecture portee;
        private int appels;

        SourceEnMemoire(DetailOffert offert) {
            this.offert = offert;
        }

        @Override
        public DetailOffert offert() {
            return offert;
        }

        @Override
        public List<LigneDeDetail> detail(ContexteAutorisation contexte, PortefeuilleRapport portefeuille,
                                          Map<String, String> ligne, PorteeDeLecture porteeRecue) {
            appels++;
            portee = porteeRecue;
            return lignes.stream().filter(element -> porteeRecue.couvre(element.equipePorteuse())).toList();
        }
    }
}
