package ca.vinaitsolution.telesoin.application.bdd.facturation;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.facturation.FaitsAvecLesServicesDeclares;
import ca.vinaitsolution.telesoin.domain.facturation.FaitsDuPrestataire;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Étapes des services déclarés dans la facturation (US-482, critère 8.5, ADR-0119). */
public class EtapesDesServicesDeclaresFactures {

    private static final ContexteAutorisation PILOTE = new ContexteAutorisation("pil",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of());
    private static final IdentifiantUsager LOUISE = new IdentifiantUsager(new UUID(82, 1));
    private static final IdentifiantValeur BAIN = new IdentifiantValeur(new UUID(82, 2));
    private static final LocalDate JOUR = LocalDate.of(2027, 1, 13);

    private boolean facture;
    private FaitsDuPrestataire.Realise declare;
    private FaitsDuPrestataire retenus;

    @Etantdonné("un service d'aide au bain déclaré par le prestataire et reconnu par l'équipe")
    public void declare() {
        declare = new FaitsDuPrestataire.Realise(LOUISE, BAIN, JOUR.plusDays(1), Duration.ofMinutes(45),
                FaitsDuPrestataire.RenduPar.LE_PRESTATAIRE);
    }

    @Etantdonné("l'établissement facture les services déclarés reconnus")
    public void allume() {
        facture = true;
    }

    @Quand("la facture du prestataire se rapproche")
    public void rapprocher() {
        FaitsDuPrestataire lus = new FaitsDuPrestataire(Map.of("NAM", LOUISE), Map.of("BAIN", BAIN), List.of(),
                List.of(), List.of(), List.of(new FaitsDuPrestataire.Realise(LOUISE, BAIN, JOUR, Duration.ofMinutes(30),
                        FaitsDuPrestataire.RenduPar.LE_PRESTATAIRE)),
                Set.of());
        retenus = new FaitsAvecLesServicesDeclares((contexte, partenaire, du, au, nams) -> lus,
                (contexte, partenaire, du, au) -> List.of(declare), etablissement -> facture)
                .faits(PILOTE, UUID.randomUUID(), JOUR, JOUR.plusDays(1), Set.of("NAM"));
    }

    @Alors("{int} service(s) rendu(s) est/sont retenu(s)")
    public void retenus(int combien) {
        assertThat(retenus.realises()).hasSize(combien);
    }
}
