package ca.vinaitsolution.telesoin.application.bdd.facturation;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.GrillesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PartenairesEnMemoire;
import ca.vinaitsolution.telesoin.application.facturation.ImporterLesGrillesTarifaires;
import ca.vinaitsolution.telesoin.domain.facturation.FaitsDuPrestataire;
import ca.vinaitsolution.telesoin.domain.facturation.Tarif;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partenaire.Coordonnees;
import ca.vinaitsolution.telesoin.domain.partenaire.EntenteDePartenariat;
import ca.vinaitsolution.telesoin.domain.partenaire.FicheDuPartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.Responsable;
import ca.vinaitsolution.telesoin.domain.partenaire.StatutDuPartenaire;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Étapes de « Grilles tarifaires importées » (US-469, CE-01 à CE-06), sur doubles en mémoire. */
public class EtapesDesGrillesTarifaires {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-01-02T15:00:00Z");
    private static final IdentifiantValeur AIDE = new IdentifiantValeur(UUID.randomUUID());
    private static final ContexteAutorisation PILOTE = new ContexteAutorisation("pil.roy", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_PILOTAGE));
    private static final String ENTETE = "reference;service;unite;prix;du;au\n";

    private final PartenairesEnMemoire.Partenaires partenaires = new PartenairesEnMemoire.Partenaires();
    private final GrillesEnMemoire grilles = new GrillesEnMemoire();
    private final UUID eesad = UUID.randomUUID();
    private Clock horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
    private ImporterLesGrillesTarifaires.VueEssai essai;
    private ImporterLesGrillesTarifaires.VueGrille grille;
    private String contenu;
    private RuntimeException refus;

    private ImporterLesGrillesTarifaires importer() {
        return new ImporterLesGrillesTarifaires(new ImporterLesGrillesTarifaires.Registres(grilles, partenaires,
                etablissement -> Map.of("AIDE", AIDE)), horloge, UUID::randomUUID);
    }

    @Etantdonné("l'EÉSAD et son entente {string} qui couvre {string}")
    public void entente(String reference, String service) {
        Coordonnees coordonnees = new Coordonnees("12, rue de la Mer", "418-555-0101", "aide@eesad.ca");
        partenaires.inscrire(Partenaire.inscrire(eesad, ICI, new FicheDuPartenaire("EÉSAD de la Côte",
                new IdentifiantValeur(UUID.randomUUID()), coordonnees, Set.of("gaspe"), Set.of(AIDE), Optional.empty(),
                List.of(new Responsable("Julie Cyr", "Directrice", coordonnees)), StatutDuPartenaire.ACTIF, null), "pil",
                MAINTENANT));
        partenaires.inscrireUneEntente(new EntenteDePartenariat(UUID.randomUUID(), eesad, ICI, reference, Set.of(AIDE),
                LocalDate.of(2027, 1, 1), Optional.empty(), "pil", MAINTENANT));
    }

    @Quand("le pilote essaie la grille {string} et {string}")
    public void essaie(String premiere, String seconde) {
        contenu = ENTETE + premiere + "\n" + seconde + "\n";
        essai = importer().essayer(PILOTE, eesad, new ImporterLesGrillesTarifaires.Fichier(contenu, null));
    }

    @Etantdonné("le pilote met en vigueur la grille {string} et {string} avec le motif {string}")
    public void metEnVigueur(String premiere, String seconde, String motif) {
        horloge = Clock.offset(horloge, java.time.Duration.ofMinutes(1));
        tenter(() -> grille = importer().mettreEnVigueur(PILOTE, eesad, new ImporterLesGrillesTarifaires.Fichier(
                ENTETE + premiere + "\n" + seconde + "\n", motif)));
    }

    @Quand("un intervenant essaie une grille")
    public void intervenant() {
        tenter(() -> importer().essayer(new ContexteAutorisation("inf", ICI, Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT)), eesad, new ImporterLesGrillesTarifaires.Fichier(ENTETE, null)));
    }

    @Alors("{int} lignes sont acceptées et aucune refusée")
    public void acceptees(int nombre) {
        assertThat(essai.acceptees()).isEqualTo(nombre);
        assertThat(essai.refus()).isEmpty();
        assertThat(essai.applicable()).isTrue();
    }

    @Alors("la ligne {int} est refusée parce que {string}")
    public void refusee(int ligne, String extrait) {
        assertThat(essai.refus()).anySatisfy(refusee -> {
            assertThat(refusee.ligne()).isEqualTo(ligne);
            assertThat(refusee.motif()).contains(extrait);
        });
    }

    @Alors("mettre cette grille en vigueur est refusé parce que {string}")
    public void miseEnVigueurRefusee(String extrait) {
        tenter(() -> importer().mettreEnVigueur(PILOTE, eesad, new ImporterLesGrillesTarifaires.Fichier(contenu,
                "Essai")));
        refuse(extrait);
    }

    @Alors("l'EÉSAD a {int} tarif(s)")
    public void tarifs(int nombre) {
        assertThat(grilles.tarifs).hasSize(nombre);
    }

    @Alors("la version {int} inscrit {int} tarifs")
    public void version(int numero, int tarifs) {
        assertThat(grille.numero()).isEqualTo(numero);
        assertThat(grille.tarifs()).isEqualTo(tarifs);
    }

    @Alors("une heure d'aide du {string} attend {long} cents")
    public void attend(String jour, long cents) {
        Tarif retenu = Tarif.enVigueur(grilles.tarifs, AIDE, LocalDate.parse(jour)).orElseThrow();
        assertThat(retenu.montant(BigDecimal.ONE)).isEqualTo(cents);
        assertThat(new FaitsDuPrestataire(Map.of(), Map.of(), List.of(), grilles.tarifs, List.of(), List.of(),
                Set.of()).tarifs()).hasSize(grilles.tarifs.size());
    }

    @Alors("côté grille, le geste est refusé parce que {string}")
    public void refuse(String extrait) {
        assertThat(refus).isNotNull().hasMessageContaining(extrait);
    }

    private void tenter(Runnable geste) {
        try {
            geste.run();
        } catch (RuntimeException refusee) {
            refus = refusee;
        }
    }
}
