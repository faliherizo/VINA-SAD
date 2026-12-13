package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.facturationusagers.CumulAuVolume;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DepotRelevesClos;
import ca.vinaitsolution.telesoin.domain.facturationusagers.EffectifsDuMois;
import ca.vinaitsolution.telesoin.domain.facturationusagers.EmpreinteDuReleve;
import ca.vinaitsolution.telesoin.domain.facturationusagers.FacturationDuType;
import ca.vinaitsolution.telesoin.domain.facturationusagers.LigneDuReleve;
import ca.vinaitsolution.telesoin.domain.facturationusagers.ModeleDeLicence;
import ca.vinaitsolution.telesoin.domain.facturationusagers.MoisDeFacturation;
import ca.vinaitsolution.telesoin.domain.facturationusagers.MoisDejaClos;
import ca.vinaitsolution.telesoin.domain.facturationusagers.Montant;
import ca.vinaitsolution.telesoin.domain.facturationusagers.ReleveClos;
import ca.vinaitsolution.telesoin.domain.facturationusagers.TotauxDuReleve;
import ca.vinaitsolution.telesoin.domain.facturationusagers.TypeDeSuivi;
import ca.vinaitsolution.telesoin.domain.facturationusagers.UsagerPseudonymise;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des relevés clos (US-630, ADR-0250) : un relevé et ses lignes, écrits ensemble une seule fois. Les
 * entités sont immuables; l'empreinte, recalculée à la lecture par {@link ReleveClos#estIntegre()}, révèle toute
 * réécriture faite hors de l'application.
 */
@Repository
public class DepotRelevesClosJpa implements DepotRelevesClos {

    private final FacturationDesUsagersRepositories.RelevesClosRepository releves;
    private final FacturationDesUsagersRepositories.LignesDesRelevesRepository lignes;

    public DepotRelevesClosJpa(FacturationDesUsagersRepositories.RelevesClosRepository releves,
                               FacturationDesUsagersRepositories.LignesDesRelevesRepository lignes) {
        this.releves = releves;
        this.lignes = lignes;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ReleveClos> de(IdentifiantEtablissement etablissement, MoisDeFacturation mois) {
        return releves.findByEtablissementAndMois(etablissement.code(), mois.toString()).map(this::releve);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReleveClos> entre(IdentifiantEtablissement etablissement, MoisDeFacturation premier,
                                  MoisDeFacturation dernier) {
        return releves.findByEtablissementAndMoisBetweenOrderByMoisAsc(etablissement.code(), premier.toString(),
                dernier.toString()).stream().map(this::releve).toList();
    }

    @Override
    @Transactional
    public void ajouter(ReleveClos releve) {
        try {
            releves.saveAndFlush(EcritureDuReleve.ligne(releve));
        } catch (DataIntegrityViolationException moisPris) {
            throw new MoisDejaClos(releve.totaux().mois());
        }
        List<LigneDeReleveClosJpa> aEcrire = new ArrayList<>();
        for (int rang = 0; rang < releve.lignes().size(); rang++) {
            aEcrire.add(ligne(releve, rang));
        }
        lignes.saveAll(aEcrire);
    }

    private static LigneDeReleveClosJpa ligne(ReleveClos releve, int rang) {
        LigneDuReleve ligne = releve.lignes().get(rang);
        LigneDeReleveClosJpa entite = new LigneDeReleveClosJpa();
        entite.setIdentifiant(UUID.randomUUID());
        entite.setEtablissement(releve.totaux().etablissement().code());
        entite.setMois(releve.totaux().mois().toString());
        entite.setRang(rang + 1);
        entite.setPseudonyme(ligne.pseudonyme().valeur());
        entite.setType(ligne.type().name());
        entite.setBasculeEnLongTerme(ligne.basculeEnLongTerme());
        return entite;
    }

    private ReleveClos releve(ReleveMensuelClosJpa entite) {
        List<LigneDuReleve> lignesDuMois = lignes
                .findByEtablissementAndMoisOrderByRangAsc(entite.getEtablissement(), entite.getMois()).stream()
                .map(ligne -> new LigneDuReleve(new UsagerPseudonymise(ligne.getPseudonyme()),
                        TypeDeSuivi.valueOf(ligne.getType()), ligne.isBasculeEnLongTerme()))
                .toList();
        return new ReleveClos(LectureDuReleve.totaux(entite), lignesDuMois, entite.getVersionDuSel(),
                new EmpreinteDuReleve(entite.getEmpreinte()), entite.getClosLe(), entite.getClosPar());
    }

    /** L'écriture des totaux d'un relevé dans sa ligne, type par type. */
    static final class EcritureDuReleve {

        private EcritureDuReleve() {
        }

        static ReleveMensuelClosJpa ligne(ReleveClos releve) {
            TotauxDuReleve totaux = releve.totaux();
            ReleveMensuelClosJpa entite = new ReleveMensuelClosJpa();
            entite.setIdentifiant(UUID.randomUUID());
            entite.setEtablissement(totaux.etablissement().code());
            entite.setMois(totaux.mois().toString());
            entite.setModele(totaux.modele().name());
            entite.setAnneeDuContrat(totaux.anneeDuContrat());
            entite.setVersionDeLaGrille(totaux.versionDeLaGrille());
            effectifs(entite, totaux.effectifs());
            courtTerme(entite, totaux.courtTerme());
            longTerme(entite, totaux.longTerme());
            entite.setMontantTotal(totaux.montantTotal().valeur());
            entite.setVersionDuSel(releve.versionDuSel());
            entite.setEmpreinte(releve.empreinte().hex());
            entite.setClosLe(releve.closLe());
            entite.setClosPar(releve.closPar());
            return entite;
        }

        private static void effectifs(ReleveMensuelClosJpa entite, EffectifsDuMois effectifs) {
            entite.setActifsAuDebut(effectifs.actifsAuDebut());
            entite.setNouveaux(effectifs.nouveaux());
            entite.setTermines(effectifs.termines());
            entite.setActifsALaFin(effectifs.actifsALaFin());
            entite.setBasculesEnLongTerme(effectifs.basculesEnLongTerme());
        }

        private static void courtTerme(ReleveMensuelClosJpa entite, FacturationDuType type) {
            entite.setFacturablesCt(type.facturables());
            entite.setCoutUnitaireAnnuelCt(type.coutUnitaireAnnuel().valeur());
            entite.setMontantCt(type.montant().valeur());
            entite.setCumulUsagersMoisCt(type.cumul().usagersMois());
            entite.setVolumeAnnuelCt(type.cumul().volumeAnnuel());
            entite.setConsommationCt(type.cumul().consommation());
            entite.setEcartAuProrataCt(type.cumul().ecartAuProrata());
            entite.setAlerteCt(type.cumul().alerte());
        }

        private static void longTerme(ReleveMensuelClosJpa entite, FacturationDuType type) {
            entite.setFacturablesLt(type.facturables());
            entite.setCoutUnitaireAnnuelLt(type.coutUnitaireAnnuel().valeur());
            entite.setMontantLt(type.montant().valeur());
            entite.setCumulUsagersMoisLt(type.cumul().usagersMois());
            entite.setVolumeAnnuelLt(type.cumul().volumeAnnuel());
            entite.setConsommationLt(type.cumul().consommation());
            entite.setEcartAuProrataLt(type.cumul().ecartAuProrata());
            entite.setAlerteLt(type.cumul().alerte());
        }
    }

    /** La lecture des totaux d'un relevé depuis sa ligne. */
    static final class LectureDuReleve {

        private LectureDuReleve() {
        }

        static TotauxDuReleve totaux(ReleveMensuelClosJpa entite) {
            EffectifsDuMois effectifs = new EffectifsDuMois(entite.getActifsAuDebut(), entite.getNouveaux(),
                    entite.getTermines(), entite.getActifsALaFin(), entite.getFacturablesCt(),
                    entite.getFacturablesLt(), entite.getBasculesEnLongTerme());
            return new TotauxDuReleve(new IdentifiantEtablissement(entite.getEtablissement()),
                    MoisDeFacturation.de(entite.getMois()), ModeleDeLicence.valueOf(entite.getModele()),
                    entite.getAnneeDuContrat(), entite.getVersionDeLaGrille(), effectifs, courtTerme(entite),
                    longTerme(entite), new Montant(entite.getMontantTotal()));
        }

        private static FacturationDuType courtTerme(ReleveMensuelClosJpa entite) {
            return new FacturationDuType(TypeDeSuivi.COURT_TERME, entite.getFacturablesCt(),
                    new Montant(entite.getCoutUnitaireAnnuelCt()), new Montant(entite.getMontantCt()),
                    new CumulAuVolume(entite.getCumulUsagersMoisCt(), entite.getVolumeAnnuelCt(),
                            entite.getConsommationCt(), entite.getEcartAuProrataCt(), entite.isAlerteCt()));
        }

        private static FacturationDuType longTerme(ReleveMensuelClosJpa entite) {
            return new FacturationDuType(TypeDeSuivi.LONG_TERME, entite.getFacturablesLt(),
                    new Montant(entite.getCoutUnitaireAnnuelLt()), new Montant(entite.getMontantLt()),
                    new CumulAuVolume(entite.getCumulUsagersMoisLt(), entite.getVolumeAnnuelLt(),
                            entite.getConsommationLt(), entite.getEcartAuProrataLt(), entite.isAlerteLt()));
        }
    }
}
