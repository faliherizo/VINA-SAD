package ca.vinaitsolution.telesoin.domain.bdd.referentiel;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partenaire.ReferentielsDesPartenaires;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.SaisieDeValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.TypeDeReferentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/**
 * Étapes de « Programmes-services du cadre normatif et prestataires de l'aide » (US-564, CE-01 à CE-05), sur les
 * déclarations mêmes que l'application sème. Les identifiants sont tirés d'un compteur : le domaine n'en tire aucun.
 */
public class EtapesDesProgrammesServicesDuCadreNormatif {

    private static final IdentifiantEtablissement ETABLISSEMENT = new IdentifiantEtablissement("SQ-GIM");
    private static final TypeDeReferentiel PROGRAMME = ReferentielsDeLOrganisation.programme();

    private final AtomicLong compteur = new AtomicLong();
    private final Supplier<UUID> identifiants = () -> new UUID(564, compteur.incrementAndGet());
    private Referentiel referentiel;

    private static List<String> codes(String liste) {
        return Arrays.stream(liste.split(",")).map(String::trim).toList();
    }

    private static List<String> codesDe(Referentiel referentiel) {
        return referentiel.valeurs().stream().map(ValeurDeReferentiel::code).toList();
    }

    @Quand("on sème les programmes d'un établissement nouveau")
    public void semerLesProgrammes() {
        referentiel = Referentiel.semer(PROGRAMME, ETABLISSEMENT, identifiants, Optional.empty());
    }

    @Quand("on sème les types de prestataires d'un établissement nouveau")
    public void semerLesPrestataires() {
        referentiel = Referentiel.semer(ReferentielsDesPartenaires.typeDePartenaire(), ETABLISSEMENT, identifiants,
                Optional.empty());
    }

    @Etantdonné("un établissement dont les programmes sont {string}")
    public void semeAvant(String programmes) {
        referentiel = Referentiel.de(PROGRAMME, ETABLISSEMENT, List.of());
        for (String code : codes(programmes)) {
            referentiel = referentiel.ajouter(new IdentifiantValeur(identifiants.get()),
                    new SaisieDeValeur(code, Libelles.francais(code), Map.of(), null, null), Optional.empty());
        }
    }

    @Etantdonné("un établissement nouveau dont le programme {string} est désactivé")
    public void desactive(String code) {
        semerLesProgrammes();
        referentiel = referentiel.desactiver(referentiel.parCode(code).orElseThrow().id());
    }

    @Quand("on complète sa semence")
    public void completer() {
        referentiel = referentiel.completerLaSemence(identifiants, Optional.empty());
    }

    @Alors("ses programmes sont, dans l'ordre, {string}")
    @Alors("ses types de prestataires sont, dans l'ordre, {string}")
    public void dansLOrdre(String attendus) {
        assertThat(codesDe(referentiel)).containsExactlyElementsOf(codes(attendus));
    }

    @Alors("le programme {string} est actif")
    public void actif(String code) {
        assertThat(referentiel.parCode(code).orElseThrow().active()).isTrue();
    }

    @Alors("le programme {string} est inactif")
    public void inactif(String code) {
        assertThat(referentiel.parCode(code).orElseThrow().active()).isFalse();
    }

    @Alors("il a {int} programmes")
    public void nombre(int attendu) {
        assertThat(referentiel.valeurs()).hasSize(attendu);
    }

    @Alors("rien ne lui manque")
    public void rienNeManque() {
        assertThat(referentiel.manqueDeSemence()).isFalse();
    }
}
