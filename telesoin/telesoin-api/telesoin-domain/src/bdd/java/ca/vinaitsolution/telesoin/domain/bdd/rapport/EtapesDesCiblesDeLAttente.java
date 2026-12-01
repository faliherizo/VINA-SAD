package ca.vinaitsolution.telesoin.domain.bdd.rapport;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.rapport.CibleDIndicateur;
import ca.vinaitsolution.telesoin.domain.rapport.CiblesDeLEtablissement;
import ca.vinaitsolution.telesoin.domain.rapport.DemandeEnAttente;
import ca.vinaitsolution.telesoin.domain.rapport.DemandeEnAttente.Regroupement;
import ca.vinaitsolution.telesoin.domain.rapport.IndicateurCible;
import ca.vinaitsolution.telesoin.domain.rapport.IndicateursDAttente;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDeCible;
import ca.vinaitsolution.telesoin.domain.rapport.StatistiqueCiblee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Et;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * Étapes de « Cibles de Santé Québec » (US-560, CE-01 à CE-11), sur les calculs mêmes que lit le rapport. Usagers,
 * services et instants de déclaration tirés de leur nom ou d'un compteur : le domaine n'en tire aucun.
 */
public class EtapesDesCiblesDeLAttente {

    private static final IdentifiantEtablissement ETABLISSEMENT = new IdentifiantEtablissement("SQ-GIM");
    private static final IdentifiantEquipe EQUIPE = new IdentifiantEquipe(new UUID(560, 1));
    private static final Regroupement USUELLE = new Regroupement(new IdentifiantValeur(new UUID(560, 2)), "Usuelle");
    private static final Instant PREMIERE_DECLARATION = Instant.parse("2026-01-01T14:00:00Z");

    private final List<DemandeEnAttente> demandes = new ArrayList<>();
    private final List<CibleDIndicateur> cibles = new ArrayList<>();
    private List<List<String>> lignes = List.of();
    private RegleMetierViolee refus;

    private static Instant midi(String jour) {
        return Instant.parse(jour + "T12:00:00Z");
    }

    private static UUID nomme(String nom) {
        return UUID.nameUUIDFromBytes(nom.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private void demande(String usager, String service, String recue, String servie, String close) {
        demandes.add(new DemandeEnAttente(new UUID(5600, demandes.size() + 1L), new IdentifiantUsager(nomme(usager)),
                EQUIPE, null, new Regroupement(new IdentifiantValeur(nomme(service)), service), USUELLE, midi(recue),
                servie == null ? null : midi(servie), close == null ? null : midi(close), false));
    }

    private CibleDIndicateur cible(IndicateurCible indicateur, StatistiqueCiblee statistique, String valeur,
                                   String du, String au) {
        return new CibleDIndicateur(new UUID(5601, cibles.size() + 1L), ETABLISSEMENT, indicateur, statistique,
                PorteeDeCible.ETABLISSEMENT, new BigDecimal(valeur),
                new CibleDIndicateur.Validite(LocalDate.parse(du), au == null ? null : LocalDate.parse(au)), null,
                new CibleDIndicateur.Declaration("pilote", PREMIERE_DECLARATION.plusSeconds(60L * cibles.size())));
    }

    private IndicateursDAttente indicateurs(String jour) {
        return new IndicateursDAttente(CiblesDeLEtablissement.de(cibles), LocalDate.parse(jour));
    }

    @Etantdonné("une demande de {string} au service {string} reçue le {string}")
    public void recue(String usager, String service, String recue) {
        demande(usager, service, recue, null, null);
    }

    @Etantdonné("une demande de {string} au service {string} reçue le {string} et servie le {string}")
    public void servie(String usager, String service, String recue, String servie) {
        demande(usager, service, recue, servie, null);
    }

    @Etantdonné("une demande de {string} au service {string} reçue le {string} et close le {string}")
    public void close(String usager, String service, String recue, String close) {
        demande(usager, service, recue, null, close);
    }

    @Etantdonné("une cible de {string} usagers en attente pour l'établissement, valide du {string}")
    public void cibleDUsagers(String valeur, String du) {
        cibles.add(cible(IndicateurCible.USAGERS_EN_ATTENTE, StatistiqueCiblee.NOMBRE, valeur, du, null));
    }

    @Etantdonné("une cible de {string} jours sur la statistique {string} de la durée pour l'établissement, "
            + "valide du {string}")
    public void cibleDeDuree(String valeur, String statistique, String du) {
        cibles.add(cible(IndicateurCible.DUREE_DE_L_ATTENTE, StatistiqueCiblee.valueOf(statistique), valeur, du, null));
    }

    @Quand("on compte les usagers en attente le {string}")
    public void compter(String jour) {
        lignes = indicateurs(jour).usagersEnAttente(demandes, midi(jour));
    }

    @Quand("on lit la durée de l'attente du {string} au {string}")
    public void duree(String debut, String fin) {
        lignes = indicateurs(fin).dureesDeLAttente(demandes, midi(debut), midi(fin));
    }

    @Alors("l'établissement compte {int} usagers et {int} demandes en attente")
    public void compte(int usagers, int nombreDeDemandes) {
        assertThat(lignes.get(0)).startsWith("ETABLISSEMENT", "", String.valueOf(usagers),
                String.valueOf(nombreDeDemandes));
    }

    @Alors("l'attente écoulée de l'établissement compte {int} demandes, moyenne {string}, médiane {string}")
    public void ecoulee(int nombre, String moyenne, String mediane) {
        assertThat(ecouleeDeLEtablissement()).startsWith("ETABLISSEMENT", "", "ECOULEE", String.valueOf(nombre),
                moyenne, mediane);
    }

    @Et("sa répartition par tranche est {string}")
    public void tranches(String attendues) {
        assertThat(ecouleeDeLEtablissement().subList(7, 12))
                .containsExactlyElementsOf(Arrays.stream(attendues.split(",")).map(String::trim).toList());
    }

    @Alors("la ligne de l'établissement se compare à la cible ainsi : statut {string}, cible {string}, écart {string}")
    public void comparaison(String statut, String cible, String ecart) {
        assertThat(lignes.get(0)).endsWith(cible, ecart, statut);
    }

    @Alors("l'attente écoulée de l'établissement se compare à la cible ainsi : statut {string}, cible {string}, "
            + "écart {string}")
    public void comparaisonDeLaDuree(String statut, String cible, String ecart) {
        assertThat(ecouleeDeLEtablissement()).endsWith(cible, ecart, statut);
    }

    @Alors("la cible en vigueur le {string} est de {string}")
    public void enVigueur(String jour, String valeur) {
        assertThat(CiblesDeLEtablissement.de(cibles).enVigueur(IndicateurCible.USAGERS_EN_ATTENTE,
                PorteeDeCible.ETABLISSEMENT, LocalDate.parse(jour)).orElseThrow().valeur())
                .isEqualByComparingTo(valeur);
    }

    @Et("l'historique compte {int} versions, dont {string} remplacée le {string}")
    public void historique(int nombre, String valeur, String jour) {
        CiblesDeLEtablissement historique = CiblesDeLEtablissement.de(cibles);
        assertThat(historique.versions()).hasSize(nombre);
        CibleDIndicateur remplacee = historique.versions().stream()
                .filter(version -> version.valeur().compareTo(new BigDecimal(valeur)) == 0).findFirst().orElseThrow();
        assertThat(historique.etat(remplacee, LocalDate.parse(jour))).isEqualTo(CiblesDeLEtablissement.Etat.REMPLACEE);
    }

    @Quand("on déclare une cible de {string} usagers en attente pour l'établissement")
    public void declarerUsagers(String valeur) {
        tenter(() -> cible(IndicateurCible.USAGERS_EN_ATTENTE, StatistiqueCiblee.NOMBRE, valeur, "2026-01-01", null));
    }

    @Quand("on déclare une cible de {string} jours sur la statistique {string} de la durée")
    public void declarerDuree(String valeur, String statistique) {
        tenter(() -> cible(IndicateurCible.DUREE_DE_L_ATTENTE, StatistiqueCiblee.valueOf(statistique), valeur,
                "2026-01-01", null));
    }

    @Quand("on déclare une cible valide du {string} au {string}")
    public void declarerValidite(String du, String au) {
        tenter(() -> cible(IndicateurCible.USAGERS_EN_ATTENTE, StatistiqueCiblee.NOMBRE, "1", du, au));
    }

    @Alors("la cible est refusée : {string}")
    public void refusee(String message) {
        assertThat(refus).isNotNull().hasMessage(message);
    }

    private List<String> ecouleeDeLEtablissement() {
        return lignes.stream().filter(ligne -> ligne.get(0).equals("ETABLISSEMENT") && ligne.get(2).equals("ECOULEE"))
                .findFirst().orElseThrow();
    }

    private void tenter(Runnable declaration) {
        try {
            declaration.run();
        } catch (RegleMetierViolee refusee) {
            refus = refusee;
        }
    }
}
