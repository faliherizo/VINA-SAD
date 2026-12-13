package ca.vinaitsolution.telesoin.application.bdd.facturationusagers;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.ContratsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FacturationDesUsagersEnMemoire;
import ca.vinaitsolution.telesoin.application.facturationusagers.DocumentExporte;
import ca.vinaitsolution.telesoin.application.facturationusagers.EtablirLesReleves;
import ca.vinaitsolution.telesoin.application.facturationusagers.FacturationDeLEtablissement;
import ca.vinaitsolution.telesoin.application.facturationusagers.FacturationParLExploitation;
import ca.vinaitsolution.telesoin.application.facturationusagers.FormatDExport;
import ca.vinaitsolution.telesoin.application.facturationusagers.RedactionDuReleve;
import ca.vinaitsolution.telesoin.application.facturationusagers.RedactionsDesReleves;
import ca.vinaitsolution.telesoin.application.facturationusagers.ReleveARediger;
import ca.vinaitsolution.telesoin.application.facturationusagers.SourcesDuReleve;
import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDeLigne;
import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDuReleve;
import ca.vinaitsolution.telesoin.domain.cles.SelDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DeclarationDuTypeDeSuivi;
import ca.vinaitsolution.telesoin.domain.facturationusagers.GrilleDePrix;
import ca.vinaitsolution.telesoin.domain.facturationusagers.ItemDuBordereau;
import ca.vinaitsolution.telesoin.domain.facturationusagers.ModeleDeLicence;
import ca.vinaitsolution.telesoin.domain.facturationusagers.Montant;
import ca.vinaitsolution.telesoin.domain.facturationusagers.PeriodeSuspendue;
import ca.vinaitsolution.telesoin.domain.facturationusagers.PrixDeLItem;
import ca.vinaitsolution.telesoin.domain.facturationusagers.SuiviDuMois;
import ca.vinaitsolution.telesoin.domain.facturationusagers.TypeDeSuivi;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.ContratDeLicence;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/** Étapes de « Facturation des usagers court terme et long terme » (US-630, CE-01 à CE-10). */
public class EtapesDeLaFacturationDesUsagers {

    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    private static final IdentifiantEtablissement PLATEFORME = new IdentifiantEtablissement("PLATEFORME");
    private static final ContexteAutorisation EXPLOITATION = new ContexteAutorisation("vina", PLATEFORME, Set.of(),
            EnumSet.of(Role.ROLE_TS_SUPER_ADMIN));

    private final DepotsEnMemoire.Etablissements etablissements = new DepotsEnMemoire.Etablissements();
    private final ContratsEnMemoire contrats = new ContratsEnMemoire();
    private final FacturationDesUsagersEnMemoire facturation = new FacturationDesUsagersEnMemoire();
    private final List<SuiviDuMois> suivis = new ArrayList<>();
    private final AtomicInteger episodes = new AtomicInteger();
    private final AtomicInteger avoirs = new AtomicInteger();
    private Instant maintenant = Instant.parse("2027-06-15T15:00:00Z");
    private IdentifiantEtablissement ici;
    private VueDuReleve releve;
    private List<VueDeLigne> detail;
    private RuntimeException refus;

    private final EtablirLesReleves releves = new EtablirLesReleves(new SourcesDuReleve(contrats, facturation,
            facturation, facturation, etablissement -> new SelDePseudonymisation(1, "sel-du-scenario-0123456789")),
            facturation, facturation);
    private final RedactionsDesReleves redactions = new RedactionsDesReleves(List.of(new RedactionDuReleve() {
        @Override
        public FormatDExport format() {
            return FormatDExport.JSON;
        }

        @Override
        public DocumentExporte rediger(ReleveARediger aRediger) {
            return new DocumentExporte(new byte[0], "application/json", aRediger.nomDeBase());
        }
    }));
    private final FacturationParLExploitation exploitation = new FacturationParLExploitation(etablissements, releves,
            facturation, redactions, new FacturationParLExploitation.Horloges(horloge(),
            etablissement -> horloge().withZone(FUSEAU), () -> new UUID(0xA, avoirs.incrementAndGet())));
    private final FacturationDeLEtablissement etablissement = new FacturationDeLEtablissement(releves, redactions);

    private Clock horloge() {
        EtapesDeLaFacturationDesUsagers etapes = this;
        return new Clock() {
            @Override
            public ZoneId getZone() {
                return java.time.ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return Clock.fixed(etapes.maintenant, zone);
            }

            @Override
            public Instant instant() {
                return etapes.maintenant;
            }
        };
    }

    // Le scénario écrit « 10.00 $ » : la devise suit le montant, comme sur le relevé imprimé.
    private static String sansDevise(String montant) {
        return montant.replace(" $", "");
    }

    private static IdentifiantUsager usager(int rang) {
        return new IdentifiantUsager(new UUID(0x630, rang));
    }

    private void tenter(Runnable geste) {
        refus = null;
        try {
            geste.run();
        } catch (RuntimeException exception) {
            refus = exception;
        }
    }

    private UUID suivre(int usager, String debut, String fin, List<PeriodeSuspendue> suspensions) {
        UUID episode = new UUID(0xE, episodes.incrementAndGet());
        suivis.add(new SuiviDuMois(episode, usager(usager), LocalDate.parse(debut),
                fin == null ? null : LocalDate.parse(fin), suspensions));
        facturation.suivant(ici, suivis.toArray(SuiviDuMois[]::new));
        return episode;
    }

    private void auCourtTerme(UUID episode) {
        facturation.ajouter(new DeclarationDuTypeDeSuivi(episode, ici, TypeDeSuivi.COURT_TERME, null,
                "Suivi post-opératoire", "inf", Instant.EPOCH));
    }

    @Etantdonné("l'établissement {string} sous contrat de 2027 à 2029, au modèle par usager")
    public void etablissementSousContrat(String code) {
        ici = new IdentifiantEtablissement(code);
        etablissements.enregistrer(Etablissement.inscrire(ici, "Établissement " + code, "vina", Instant.EPOCH));
        contrats.enregistrer(new ContratDeLicence(ici, "Lot 1", LocalDate.of(2027, 1, 1), LocalDate.of(2029, 12, 31),
                1, 0, null, 80, "Canada — Québec"));
    }

    @Etantdonné("la grille de l'an 1 : long terme {string} $, court terme {string}")
    public void grille(String longTerme, String courtTerme) {
        facturation.ajouter(new GrilleDePrix(ici, 1, ModeleDeLicence.USAGERS, List.of(
                new PrixDeLItem(ItemDuBordereau.ITEM_11, 1, Montant.de(longTerme), 10L),
                new PrixDeLItem(ItemDuBordereau.ITEM_12, 1, Montant.de(sansDevise(courtTerme)), 5L)), 80, Instant.EPOCH, "vina"));
    }

    @Etantdonné("un suivi de l'usager {int} ouvert le {string}")
    public void suivi(int usager, String debut) {
        suivre(usager, debut, null, List.of());
    }

    @Etantdonné("un suivi de l'usager {int} ouvert le {string}, déclaré au court terme")
    public void suiviCourtTerme(int usager, String debut) {
        auCourtTerme(suivre(usager, debut, null, List.of()));
    }

    @Etantdonné("un suivi de l'usager {int} ouvert le {string} et clos le {string}, déclaré au court terme")
    public void suiviCourtTermeClos(int usager, String debut, String fin) {
        auCourtTerme(suivre(usager, debut, fin, List.of()));
    }

    @Etantdonné("un suivi de l'usager {int} ouvert le {string}, suspendu du {string} au {string}")
    public void suiviSuspendu(int usager, String debut, String suspendu, String reactive) {
        suivre(usager, debut, null, List.of(new PeriodeSuspendue(LocalDate.parse(suspendu),
                LocalDate.parse(reactive))));
    }

    @Etantdonné("nous sommes le {string}")
    public void maintenant(String instant) {
        maintenant = Instant.parse(instant);
    }

    @Etantdonné("l'exploitation a clos {string}")
    public void dejaClos(String mois) {
        exploitation.clore(EXPLOITATION, ici.code(), mois);
    }

    @Quand("l'exploitation lit le relevé de {string}")
    public void lire(String mois) {
        releve = exploitation.releve(EXPLOITATION, ici.code(), mois);
    }

    @Quand("l'exploitation clôt {string}")
    public void clore(String mois) {
        tenter(() -> exploitation.clore(EXPLOITATION, ici.code(), mois));
    }

    @Quand("l'exploitation émet sur {string} un avoir de {string} $ pour {string}")
    public void avoir(String mois, String montant, String motif) {
        tenter(() -> releve = exploitation.emettreUnAvoir(EXPLOITATION, ici.code(), mois,
                new FacturationParLExploitation.SaisieDAvoir(montant, motif)));
    }

    @Quand("l'exploitation demande le détail de {string}")
    public void detailParLExploitation(String mois) {
        tenter(() -> etablissement.lignes(EXPLOITATION, mois, Pagination.de(0, 50)));
    }

    @Quand("l'administration de {string} lit le détail de {string}")
    public void detailParLAdministration(String code, String mois) {
        ContexteAutorisation administration = new ContexteAutorisation("admin", new IdentifiantEtablissement(code),
                Set.of(), EnumSet.of(Role.ROLE_TS_ADMINISTRATION), Set.of(FacturationDeLEtablissement.PERMISSION));
        detail = etablissement.lignes(administration, mois, Pagination.de(0, 50)).elements();
    }

    @Quand("une intervenante de {string} lit le détail de {string}")
    public void detailParUneIntervenante(String code, String mois) {
        ContexteAutorisation intervenante = new ContexteAutorisation("inf", new IdentifiantEtablissement(code),
                Set.of(), EnumSet.of(Role.ROLE_TS_INTERVENANT));
        tenter(() -> etablissement.lignes(intervenante, mois, Pagination.de(0, 50)));
    }

    @Alors("le relevé compte {int} facturable(s) au long terme pour {string}")
    public void longTerme(int facturables, String montant) {
        assertThat(releve.totaux().longTerme().facturables()).isEqualTo(facturables);
        assertThat(releve.totaux().longTerme().montant()).isEqualTo(sansDevise(montant));
    }

    @Alors("le relevé compte {int} facturable(s) au long terme")
    public void longTerme(int facturables) {
        assertThat(releve.totaux().longTerme().facturables()).isEqualTo(facturables);
    }

    @Alors("le relevé compte {int} facturable(s) au court terme")
    public void courtTerme(int facturables) {
        assertThat(releve.totaux().courtTerme().facturables()).isEqualTo(facturables);
    }

    @Alors("le relevé compte {int} usager(s) passé(s) au long terme")
    public void bascules(int nombre) {
        assertThat(releve.totaux().effectifs().basculesEnLongTerme()).isEqualTo(nombre);
    }

    @Alors("le montant total du relevé est {string}")
    public void montantTotal(String montant) {
        assertThat(releve.totaux().montantTotal()).isEqualTo(sansDevise(montant));
    }

    @Alors("la facturation refuse le geste : {string}")
    public void refuse(String motif) {
        assertThat(refus).as("le geste devait être refusé").isNotNull();
        assertThat(refus.getMessage()).contains(motif);
    }

    @Alors("le relevé de {string} est clos, son empreinte vérifiée")
    public void clos(String mois) {
        assertThat(refus).isNull();
        VueDuReleve clos = exploitation.releve(EXPLOITATION, ici.code(), mois);
        assertThat(clos.cloture().empreinte()).hasSize(64);
        assertThat(clos.cloture().integre()).isTrue();
    }

    @Alors("le montant net de {string} est {string}")
    public void montantNet(String mois, String montant) {
        assertThat(refus).isNull();
        assertThat(exploitation.releve(EXPLOITATION, ici.code(), mois).montantNet()).isEqualTo(sansDevise(montant));
    }

    @Alors("le détail compte {int} ligne au long terme, sous un pseudonyme de 16 chiffres, sans l'identifiant de l'usager {int}")
    public void detail(int lignes, int usager) {
        assertThat(detail).hasSize(lignes).allSatisfy(ligne -> {
            assertThat(ligne.type()).isEqualTo(TypeDeSuivi.LONG_TERME.name());
            assertThat(ligne.pseudonyme()).matches("[0-9a-f]{16}");
            assertThat(ligne.toString()).doesNotContain(usager(usager).valeur().toString());
        });
    }
}
