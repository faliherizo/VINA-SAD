package ca.vinaitsolution.telesoin.domain.bdd.usager;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.AutorisationDHeures;
import ca.vinaitsolution.telesoin.domain.usager.HistoriqueDesAutorisationsDHeures;
import ca.vinaitsolution.telesoin.domain.usager.HistoriqueDesAutorisationsDHeures.Etat;
import ca.vinaitsolution.telesoin.domain.usager.Periodicite;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Et;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Étapes de « Heures autorisées CES/AAD au dossier » (US-559, CE-01 à CE-07). Identifiants et instants tirés de
 * compteurs : le domaine n'en tire aucun.
 */
public class EtapesDesHeuresAutoriseesAuDossier {

    private static final IdentifiantEtablissement ETABLISSEMENT = new IdentifiantEtablissement("SQ-GIM");
    private static final IdentifiantUsager USAGER = new IdentifiantUsager(new UUID(559, 1));
    private static final IdentifiantValeur AIDE = new IdentifiantValeur(new UUID(559, 2));
    private static final Instant PREMIERE = Instant.parse("2026-11-01T14:00:00Z");

    private final List<AutorisationDHeures> autorisations = new ArrayList<>();
    private RegleMetierViolee refus;

    @Etantdonné("{int} heures par {string} autorisées du {string} au {string}")
    public void autoriseesDuAu(int heures, String periodicite, String du, String au) {
        inscrire(heures, periodicite, new AutorisationDHeures.Validite(LocalDate.parse(du),
                Optional.of(LocalDate.parse(au))), Optional.empty());
    }

    @Etantdonné("{int} heures par {string} autorisées depuis le {string}")
    public void autoriseesDepuis(int heures, String periodicite, String du) {
        inscrire(heures, periodicite, new AutorisationDHeures.Validite(LocalDate.parse(du), Optional.empty()),
                Optional.empty());
    }

    @Et("{int} heures par {string} autorisées depuis le {string} en remplacement des {int} heures")
    public void remplacement(int heures, String periodicite, String du, int remplacees) {
        UUID ancienne = historique().exigerRemplacable(parHeures(remplacees).identifiant()).identifiant();
        inscrire(heures, periodicite, new AutorisationDHeures.Validite(LocalDate.parse(du), Optional.empty()),
                Optional.of(ancienne));
    }

    @Quand("on remplace de nouveau les {int} heures")
    public void remplacerDeNouveau(int heures) {
        refus = refus(() -> historique().exigerRemplacable(parHeures(heures).identifiant()));
    }

    @Quand("on autorise {string} heures par {string}")
    public void autoriser(String heures, String periodicite) {
        refus = refus(() -> new AutorisationDHeures.HeuresParPeriode(new BigDecimal(heures),
                Periodicite.valueOf(periodicite)));
    }

    @Quand("on autorise des heures du {string} au {string}")
    public void aRebours(String du, String au) {
        refus = refus(() -> new AutorisationDHeures.Validite(LocalDate.parse(du), Optional.of(LocalDate.parse(au))));
    }

    @Alors("le {string}, l'autorisation de {int} heures est {string}")
    public void etat(String jour, int heures, String etat) {
        assertThat(ligne(heures).etatLe(LocalDate.parse(jour))).isEqualTo(Etat.valueOf(etat));
    }

    @Alors("le {string}, seules {int} heures par {string} sont autorisées")
    public void seules(String jour, int heures, String periodicite) {
        List<AutorisationDHeures> enVigueur = historique().enVigueurLe(LocalDate.parse(jour));
        assertThat(enVigueur).hasSize(1);
        assertThat(enVigueur.getFirst().termes().heures()).isEqualTo(new AutorisationDHeures.HeuresParPeriode(
                BigDecimal.valueOf(heures), Periodicite.valueOf(periodicite)));
    }

    @Alors("l'historique des heures compte {int} autorisations, dont celle de {int} heures remplacée")
    public void remplacee(int nombre, int heures) {
        assertThat(historique().lignes()).hasSize(nombre);
        assertThat(ligne(heures).remplaceePar()).isPresent();
    }

    @Alors("l'autorisation d'heures est refusée : {string}")
    public void refusee(String message) {
        assertThat(refus).isNotNull();
        assertThat(refus.getMessage()).isEqualTo(message);
    }

    @Alors("aucun champ d'une autorisation d'heures ne porte d'heures effectuées")
    public void aucuneHeureEffectuee() {
        for (Class<?> type : List.of(AutorisationDHeures.class, AutorisationDHeures.Termes.class,
                AutorisationDHeures.HeuresParPeriode.class, AutorisationDHeures.Validite.class,
                AutorisationDHeures.Visee.class, AutorisationDHeures.Decision.class)) {
            assertThat(Arrays.stream(type.getRecordComponents()).map(RecordComponent::getName))
                    .noneMatch(nom -> nom.toLowerCase().contains("effectu"));
        }
    }

    private void inscrire(int heures, String periodicite, AutorisationDHeures.Validite validite,
                          Optional<UUID> remplace) {
        AutorisationDHeures.Termes termes = new AutorisationDHeures.Termes(new AutorisationDHeures.HeuresParPeriode(
                BigDecimal.valueOf(heures), Periodicite.valueOf(periodicite)), validite,
                new AutorisationDHeures.Visee(AIDE, Optional.of("Aide au bain")));
        autorisations.add(new AutorisationDHeures(new UUID(559, 100 + autorisations.size()), USAGER, ETABLISSEMENT,
                termes, new AutorisationDHeures.Decision(validite.du(), Optional.empty(), "inf.tremblay",
                        PREMIERE.plusSeconds(60L * autorisations.size())), remplace));
    }

    private AutorisationDHeures parHeures(int heures) {
        return ligne(heures).autorisation();
    }

    private HistoriqueDesAutorisationsDHeures.Ligne ligne(int heures) {
        BigDecimal attendues = BigDecimal.valueOf(heures).setScale(2);
        return historique().lignes().stream()
                .filter(ligne -> ligne.autorisation().termes().heures().heures().equals(attendues)).findFirst()
                .orElseThrow();
    }

    private HistoriqueDesAutorisationsDHeures historique() {
        return HistoriqueDesAutorisationsDHeures.de(autorisations);
    }

    private static RegleMetierViolee refus(Runnable geste) {
        try {
            geste.run();
            return null;
        } catch (RegleMetierViolee refusee) {
            return refusee;
        }
    }
}
