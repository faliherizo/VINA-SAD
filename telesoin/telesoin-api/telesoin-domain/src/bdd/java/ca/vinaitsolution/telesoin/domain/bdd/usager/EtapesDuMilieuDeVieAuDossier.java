package ca.vinaitsolution.telesoin.domain.bdd.usager;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.usager.HistoriqueDesMilieuxDeVie;
import ca.vinaitsolution.telesoin.domain.usager.MilieuDeVie;
import ca.vinaitsolution.telesoin.domain.usager.ReferentielsDeLaFiche;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Et;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/**
 * Étapes de « Milieu de vie au dossier, historisé » (US-558, CE-01 à CE-07), sur la déclaration même que l'application
 * sème. Identifiants et instants de déclaration tirés de compteurs : le domaine n'en tire aucun.
 */
public class EtapesDuMilieuDeVieAuDossier {

    private static final IdentifiantEtablissement ETABLISSEMENT = new IdentifiantEtablissement("SQ-GIM");
    private static final IdentifiantUsager USAGER = new IdentifiantUsager(new UUID(558, 1));
    private static final Instant PREMIERE_DECLARATION = Instant.parse("2026-11-01T14:00:00Z");

    private final AtomicLong compteur = new AtomicLong();
    private final Supplier<UUID> identifiants = () -> new UUID(558, 100 + compteur.incrementAndGet());
    private final Referentiel milieux = Referentiel.semer(ReferentielsDeLaFiche.milieuDeVie(), ETABLISSEMENT,
            identifiants, Optional.empty());
    private final List<MilieuDeVie> declarations = new ArrayList<>();
    private Referentiel seme;
    private RegleMetierViolee refus;

    @Quand("on sème les milieux de vie d'un établissement nouveau")
    public void semer() {
        seme = Referentiel.semer(ReferentielsDeLaFiche.milieuDeVie(), ETABLISSEMENT, identifiants, Optional.empty());
    }

    @Alors("ses milieux de vie sont, dans l'ordre, {string}")
    public void dansLOrdre(String attendus) {
        assertThat(seme.valeurs().stream().map(ValeurDeReferentiel::code).toList())
                .containsExactlyElementsOf(Arrays.stream(attendus.split(",")).map(String::trim).toList());
    }

    @Etantdonné("un usager déclaré {string} au {string} depuis le {string}")
    @Et("déclaré {string} au {string} depuis le {string}")
    public void declare(String type, String adresse, String depuis) {
        Instant le = PREMIERE_DECLARATION.plusSeconds(60L * declarations.size());
        declarations.add(new MilieuDeVie(identifiants.get(), USAGER, ETABLISSEMENT,
                new MilieuDeVie.Lieu(type(type), Optional.empty(), Optional.empty(), adresse), LocalDate.parse(depuis),
                new MilieuDeVie.Declaration("inf.tremblay", le)));
    }

    @Alors("le {string}, il vit en {string} au {string}")
    public void vitEn(String jour, String type, String adresse) {
        MilieuDeVie enVigueur = historique().enVigueurLe(LocalDate.parse(jour)).orElseThrow();
        assertThat(enVigueur.lieu().type()).isEqualTo(type(type));
        assertThat(enVigueur.lieu().adresse()).isEqualTo(adresse);
    }

    @Alors("la période en {string} finit le {string}")
    public void finit(String type, String jour) {
        assertThat(historique().periodes().stream().filter(periode -> periode.milieu().lieu().type().equals(type(type)))
                .findFirst().orElseThrow().jusquAu()).contains(LocalDate.parse(jour));
    }

    @Alors("l'historique compte {int} déclarations, dont {string} remplacée")
    public void remplacee(int nombre, String type) {
        List<HistoriqueDesMilieuxDeVie.Periode> periodes = historique().periodes();
        assertThat(periodes).hasSize(nombre);
        assertThat(periodes.stream().filter(HistoriqueDesMilieuxDeVie.Periode::remplacee)
                .map(periode -> periode.milieu().lieu().type())).containsExactly(type(type));
    }

    @Alors("le {string}, aucun milieu de vie n'est connu")
    public void aucun(String jour) {
        assertThat(historique().enVigueurLe(LocalDate.parse(jour))).isEmpty();
    }

    @Quand("on déclare un milieu {string} sans adresse")
    public void sansAdresse(String type) {
        refus = refus(() -> new MilieuDeVie.Lieu(type(type), Optional.empty(), Optional.empty(), "  "));
    }

    @Quand("on déclare un milieu sans type au {string}")
    public void sansType(String adresse) {
        refus = refus(() -> new MilieuDeVie.Lieu(null, Optional.empty(), Optional.empty(), adresse));
    }

    @Alors("la déclaration est refusée : {string}")
    public void refusee(String message) {
        assertThat(refus).isNotNull();
        assertThat(refus.getMessage()).isEqualTo(message);
    }

    private HistoriqueDesMilieuxDeVie historique() {
        return HistoriqueDesMilieuxDeVie.de(declarations);
    }

    private IdentifiantValeur type(String code) {
        return milieux.parCode(code).orElseThrow().id();
    }

    private static RegleMetierViolee refus(Runnable declaration) {
        try {
            declaration.run();
            return null;
        } catch (RegleMetierViolee refusee) {
            return refusee;
        }
    }
}
