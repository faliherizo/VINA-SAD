package ca.vinaitsolution.telesoin.application.facturationusagers;

import ca.vinaitsolution.telesoin.application.doubles.ContratsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FacturationDesUsagersEnMemoire;
import ca.vinaitsolution.telesoin.domain.cles.SelDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DeclarationDuTypeDeSuivi;
import ca.vinaitsolution.telesoin.domain.facturationusagers.GrilleDePrix;
import ca.vinaitsolution.telesoin.domain.facturationusagers.ItemDuBordereau;
import ca.vinaitsolution.telesoin.domain.facturationusagers.ModeleDeLicence;
import ca.vinaitsolution.telesoin.domain.facturationusagers.Montant;
import ca.vinaitsolution.telesoin.domain.facturationusagers.PrixDeLItem;
import ca.vinaitsolution.telesoin.domain.facturationusagers.SuiviDuMois;
import ca.vinaitsolution.telesoin.domain.facturationusagers.TypeDeSuivi;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.ContratDeLicence;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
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

/** Le monde des essais de la facturation des usagers (US-630) : deux établissements, un contrat, une grille. */
final class MondeDeLaFacturation {

    static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    static final IdentifiantEtablissement LA_BAS = IdentifiantEtablissement.abitibiTemiscamingue();
    static final IdentifiantEtablissement PLATEFORME = new IdentifiantEtablissement("PLATEFORME");
    static final ZoneId FUSEAU = ZoneId.of("America/Toronto");

    static final ContexteAutorisation EXPLOITATION = new ContexteAutorisation("vina", PLATEFORME, Set.of(),
            EnumSet.of(Role.ROLE_TS_SUPER_ADMIN));
    static final ContexteAutorisation ADMINISTRATION_ICI = new ContexteAutorisation("admin-ici", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_ADMINISTRATION), Set.of(FacturationDeLEtablissement.PERMISSION));
    static final ContexteAutorisation ADMINISTRATION_LA_BAS = new ContexteAutorisation("admin-la-bas", LA_BAS,
            Set.of(), EnumSet.of(Role.ROLE_TS_ADMINISTRATION), Set.of(FacturationDeLEtablissement.PERMISSION));

    static IdentifiantUsager usager(int rang) {
        return new IdentifiantUsager(new UUID(0x630, rang));
    }

    static UUID episode(int rang) {
        return new UUID(0xE, rang);
    }

    final DepotsEnMemoire.Etablissements etablissements = new DepotsEnMemoire.Etablissements();
    final ContratsEnMemoire contrats = new ContratsEnMemoire();
    final FacturationDesUsagersEnMemoire facturation = new FacturationDesUsagersEnMemoire();
    final List<ReleveARediger> rediges = new ArrayList<>();
    final AtomicInteger avoirsEmis = new AtomicInteger();
    Instant maintenant = Instant.parse("2027-04-10T16:00:00Z");

    final EtablirLesReleves releves = new EtablirLesReleves(new SourcesDuReleve(contrats, facturation, facturation,
            facturation, etablissement -> new SelDePseudonymisation(4, "sel-de-l-essai-0123456789")),
            facturation, facturation);
    final RedactionsDesReleves redactions = new RedactionsDesReleves(List.of(redaction(FormatDExport.CSV),
            redaction(FormatDExport.JSON)));
    final FacturationParLExploitation exploitation = new FacturationParLExploitation(etablissements, releves,
            facturation, redactions, new FacturationParLExploitation.Horloges(horloge(),
            etablissement -> horloge().withZone(FUSEAU), () -> new UUID(0xA, avoirsEmis.incrementAndGet())));
    final FacturationDeLEtablissement etablissement = new FacturationDeLEtablissement(releves, redactions);
    final GererLaGrilleDePrix grille = new GererLaGrilleDePrix(etablissements, facturation, horloge());

    MondeDeLaFacturation() {
        etablissements.enregistrer(Etablissement.inscrire(ICI, "Capitale-Nationale", "vina", Instant.EPOCH));
        etablissements.enregistrer(Etablissement.inscrire(LA_BAS, "Abitibi", "vina", Instant.EPOCH));
        contrats.enregistrer(new ContratDeLicence(ICI, "Lot 1", LocalDate.of(2027, 1, 1), LocalDate.of(2029, 12, 31),
                1, 0, null, 80, "Canada — Québec"));
    }

    /** L'horloge du monde : elle suit {@link #maintenant}, qu'un essai avance. */
    Clock horloge() {
        MondeDeLaFacturation monde = this;
        return new Clock() {
            @Override
            public ZoneId getZone() {
                return java.time.ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return Clock.fixed(monde.maintenant, zone);
            }

            @Override
            public Instant instant() {
                return monde.maintenant;
            }
        };
    }

    /** Grille par usager : long terme 120 $ (volume 10), court terme 60 $ (volume 5), an 1. */
    MondeDeLaFacturation avecLaGrille() {
        facturation.ajouter(new GrilleDePrix(ICI, 1, ModeleDeLicence.USAGERS, List.of(
                new PrixDeLItem(ItemDuBordereau.ITEM_11, 1, Montant.de("120"), 10L),
                new PrixDeLItem(ItemDuBordereau.ITEM_12, 1, Montant.de("60"), 5L)), 80, Instant.EPOCH, "vina"));
        return this;
    }

    /** Mars 2027 : un long terme ouvert, deux courts termes, dont un clos le 20. */
    MondeDeLaFacturation avecLesSuivis() {
        facturation.suivant(ICI,
                new SuiviDuMois(episode(1), usager(1), LocalDate.of(2027, 1, 5), null, List.of()),
                new SuiviDuMois(episode(2), usager(2), LocalDate.of(2027, 3, 10), null, List.of()),
                new SuiviDuMois(episode(3), usager(3), LocalDate.of(2027, 2, 1), LocalDate.of(2027, 3, 20),
                        List.of()));
        facturation.ajouter(new DeclarationDuTypeDeSuivi(episode(2), ICI, TypeDeSuivi.COURT_TERME,
                LocalDate.of(2027, 4, 30), null, "inf", Instant.EPOCH));
        facturation.ajouter(new DeclarationDuTypeDeSuivi(episode(3), ICI, TypeDeSuivi.COURT_TERME,
                LocalDate.of(2027, 3, 20), null, "inf", Instant.EPOCH));
        return this;
    }

    private RedactionDuReleve redaction(FormatDExport format) {
        return new RedactionDuReleve() {
            @Override
            public FormatDExport format() {
                return format;
            }

            @Override
            public DocumentExporte rediger(ReleveARediger releve) {
                rediges.add(releve);
                return new DocumentExporte(new byte[] {1}, format.name(), releve.nomDeBase());
            }
        };
    }
}
