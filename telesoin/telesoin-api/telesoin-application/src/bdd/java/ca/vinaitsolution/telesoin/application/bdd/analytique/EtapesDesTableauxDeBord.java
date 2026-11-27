package ca.vinaitsolution.telesoin.application.bdd.analytique;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.analytique.ComposerDesGraphiquesAnalytiques;
import ca.vinaitsolution.telesoin.application.analytique.DoublesAnalytiques;
import ca.vinaitsolution.telesoin.application.analytique.GererLesTableauxDeBord;
import ca.vinaitsolution.telesoin.domain.analytique.ActivationAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.Cellule;
import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.DonneesDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.MesureDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.PointDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.RegroupementDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.TableauDeBord;
import ca.vinaitsolution.telesoin.domain.analytique.TuileDeTableau;
import ca.vinaitsolution.telesoin.domain.analytique.TypeDeGraphique;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDuPartage;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Étapes de « Tableaux de bord graphiques » (US-530, CE-01 à CE-10), sur les cas d'utilisation et des doubles en
 * mémoire (ADR-0139).
 */
public class EtapesDesTableauxDeBord {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-CN");
    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2026-11-26T14:00:00Z"), ZoneOffset.UTC);
    private static final String CONSTRUIRE = "rapports.analytique.construire";
    private static final String PARTAGER = "rapports.vues.partager";

    private final DoublesAnalytiques.Lecteur lecteur = new DoublesAnalytiques.Lecteur();
    private final DoublesAnalytiques.Agregateur agregateur = new DoublesAnalytiques.Agregateur();
    private final DoublesAnalytiques.Activations activations = new DoublesAnalytiques.Activations();
    private final DoublesAnalytiques.Tableaux depot = new DoublesAnalytiques.Tableaux();
    private final ComposerDesGraphiquesAnalytiques graphiques = new ComposerDesGraphiquesAnalytiques(lecteur,
            agregateur, activations);
    private final GererLesTableauxDeBord tableaux = new GererLesTableauxDeBord(depot, lecteur, activations, HORLOGE,
            UUID::randomUUID);

    private DonneesDeGraphique donnees;
    private RuntimeException refus;
    private List<TableauDeBord> vus = List.of();
    private final List<IdentifiantEtablissement> lecturesPourMarc = new ArrayList<>();

    private static ContexteAutorisation qui(String utilisateur, Role role, String... permissions) {
        return new ContexteAutorisation(utilisateur, ICI, Set.of(), Set.of(role), Set.of(permissions));
    }

    private static ContexteAutorisation pilote(String utilisateur) {
        return qui(utilisateur, Role.ROLE_TS_PILOTAGE, CONSTRUIRE, PARTAGER);
    }

    private static DefinitionDeGraphique graphique(TypeDeGraphique type, String colonne) {
        return new DefinitionDeGraphique("demandes", type, MesureDeGraphique.compte(),
                RegroupementDeGraphique.parValeur(colonne), List.of());
    }

    private static TableauDeBord.Contenu suivi(PorteeDuPartage partage) {
        return new TableauDeBord.Contenu("Suivi", List.of(
                new TuileDeTableau("Par état", graphique(TypeDeGraphique.ANNEAU, "etat")),
                new TuileDeTableau("Total", new DefinitionDeGraphique("demandes", TypeDeGraphique.INDICATEUR,
                        MesureDeGraphique.compte(), null, List.of()))), partage);
    }

    private void tenter(Runnable geste) {
        try {
            geste.run();
        } catch (RuntimeException leve) {
            refus = leve;
        }
    }

    @Etantdonné("un établissement dont les tableaux de bord sont ouverts")
    public void ouverts() {
        activations.parEtablissement.put(ICI, new ActivationAnalytique(false, false, true));
    }

    @Etantdonné("des groupes lus {string}")
    public void groupes(String groupes) {
        Arrays.stream(groupes.split(",")).map(groupe -> groupe.split("=")).forEach(paire -> agregateur.points.add(
                PointDeGraphique.de(new Cellule.Texte(paire[0]), new BigDecimal(paire[1]))));
    }

    @Quand("le pilote compose un anneau des demandes par {string}")
    public void anneau(String colonne) {
        tenter(() -> donnees = graphiques.composer(pilote("louise"), graphique(TypeDeGraphique.ANNEAU, colonne)));
    }

    @Quand("le pilote compose des lignes des demandes par {string}")
    public void lignes(String colonne) {
        tenter(() -> donnees = graphiques.composer(pilote("louise"), graphique(TypeDeGraphique.LIGNES, colonne)));
    }

    @Quand("une intervenante compose un anneau des demandes par {string}")
    public void intervenante(String colonne) {
        tenter(() -> graphiques.composer(qui("lea", Role.ROLE_TS_INTERVENANT), graphique(TypeDeGraphique.ANNEAU,
                colonne)));
    }

    @Alors("le graphique montre {string}")
    public void montre(String attendu) {
        assertThat(donnees.points().stream().map(point -> (point.autres() ? "autres" : point.etiquette().enTexte())
                + "=" + point.nombre().orElseThrow().toPlainString()).collect(Collectors.joining(",")))
                .isEqualTo(attendu);
    }

    @Alors("l'agrégation vise l'établissement du pilote")
    public void etablissementDuPilote() {
        assertThat(agregateur.etablissement).isEqualTo(ICI);
    }

    @Alors("le graphique est refusé en disant {string}")
    public void refuse(String texte) {
        assertThat(refus).isNotNull().hasMessageContaining(texte);
    }

    @Alors("aucune agrégation n'a été lue")
    public void rienLu() {
        assertThat(agregateur.derniere).isNull();
    }

    @Etantdonné("Louise a partagé le tableau « Suivi » à l'établissement")
    public void louisePartage() {
        tableaux.enregistrer(pilote("louise"), suivi(PorteeDuPartage.ETABLISSEMENT));
    }

    @Quand("Marc ouvre les tableaux de bord et rafraîchit « Suivi »")
    public void marcRafraichit() {
        ContexteAutorisation marc = qui("marc", Role.ROLE_TS_EXTRACTION, CONSTRUIRE);
        vus = tableaux.lister(marc);
        for (TuileDeTableau tuile : vus.getFirst().tuiles()) {
            agregateur.etablissement = null;
            graphiques.composer(marc, tuile.graphique());
            lecturesPourMarc.add(agregateur.etablissement);
        }
    }

    @Alors("Marc voit « Suivi » et chacune de ses {int} tuiles est lue pour lui")
    public void marcVoit(int tuiles) {
        assertThat(vus).extracting(TableauDeBord::nom).containsExactly("Suivi");
        assertThat(lecturesPourMarc).hasSize(tuiles).containsOnly(ICI);
    }

    @Quand("Marc tente de supprimer « Suivi »")
    public void marcSupprime() {
        String identifiant = depot.tous.keySet().iterator().next().toString();
        tenter(() -> tableaux.supprimer(pilote("marc"), identifiant));
    }

    @Alors("« Suivi » est toujours enregistré")
    public void toujoursLa() {
        assertThat(depot.tous.values()).extracting(TableauDeBord::nom).containsExactly("Suivi");
    }

    @Quand("une évaluatrice sans droit de partage enregistre le tableau « Suivi » pour l'établissement")
    public void sansPartage() {
        tenter(() -> tableaux.enregistrer(qui("eve", Role.ROLE_TS_EXTRACTION, CONSTRUIRE),
                suivi(PorteeDuPartage.ETABLISSEMENT)));
    }

    @Quand("le pilote enregistre un tableau dont une tuile lit la vue {string}")
    public void tuileIllisible(String vue) {
        tenter(() -> tableaux.enregistrer(pilote("louise"), new TableauDeBord.Contenu("Suivi", List.of(
                new TuileDeTableau("Usagers", new DefinitionDeGraphique(vue, TypeDeGraphique.INDICATEUR,
                        MesureDeGraphique.compte(), null, List.of()))), PorteeDuPartage.PERSONNELLE)));
    }

    @Alors("aucun tableau n'est enregistré")
    public void aucunTableau() {
        assertThat(depot.tous).isEmpty();
    }
}
