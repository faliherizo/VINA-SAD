package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.communication.sonnerie.AppareilDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.DepotAppareilsDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.JetonDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.VoieDeSonnerie;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur JPA des appareils de sonnerie (US-634, ADR-0251, Liquibase 390 / 391). */
@Repository
public class DepotAppareilsDeSonnerieJpa implements DepotAppareilsDeSonnerie {

    /** Les lignes, par établissement et empreinte du jeton. */
    public interface AppareilsDeSonnerieRepository
            extends JpaRepository<AppareilDeSonnerieJpa, AppareilDeSonnerieJpa.Cle> {

        List<AppareilDeSonnerieJpa> findByEtablissementAndUsagerIdOrderByEnregistreLeAsc(String etablissement,
                                                                                        UUID usagerId);
    }

    private final AppareilsDeSonnerieRepository lignes;

    public DepotAppareilsDeSonnerieJpa(AppareilsDeSonnerieRepository lignes) {
        this.lignes = lignes;
    }

    @Override
    @Transactional
    public void enregistrer(AppareilDeSonnerie appareil) {
        String etablissement = appareil.etablissement().code();
        String empreinte = empreinte(appareil.jeton().valeur());
        AppareilDeSonnerieJpa ligne = lignes.findById(new AppareilDeSonnerieJpa.Cle(etablissement, empreinte))
                .orElseGet(() -> new AppareilDeSonnerieJpa(etablissement, empreinte));
        ligne.inscrire(appareil.jeton().valeur(), appareil.jeton().voie().name(), appareil.utilisateur(),
                appareil.usager().valeur(), appareil.enregistreLe());
        lignes.save(ligne);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AppareilDeSonnerie> duDossier(IdentifiantEtablissement etablissement, IdentifiantUsager usager) {
        return lignes.findByEtablissementAndUsagerIdOrderByEnregistreLeAsc(etablissement.code(), usager.valeur())
                .stream().map(DepotAppareilsDeSonnerieJpa::appareil).toList();
    }

    @Override
    @Transactional
    public void retirer(IdentifiantEtablissement etablissement, JetonDeSonnerie jeton) {
        lignes.deleteById(new AppareilDeSonnerieJpa.Cle(etablissement.code(), empreinte(jeton.valeur())));
    }

    @Override
    @Transactional
    public void retirerDe(IdentifiantEtablissement etablissement, String utilisateur, String jeton) {
        Optional<AppareilDeSonnerieJpa> ligne =
                lignes.findById(new AppareilDeSonnerieJpa.Cle(etablissement.code(), empreinte(jeton)));
        if (ligne.isPresent() && ligne.get().utilisateur().equals(utilisateur)) {
            lignes.delete(ligne.get());
        }
    }

    private static AppareilDeSonnerie appareil(AppareilDeSonnerieJpa ligne) {
        return new AppareilDeSonnerie(new IdentifiantEtablissement(ligne.etablissement()), ligne.utilisateur(),
                new IdentifiantUsager(ligne.usagerId()),
                new JetonDeSonnerie(VoieDeSonnerie.valueOf(ligne.voie()), ligne.jeton()), ligne.enregistreLe());
    }

    /** L'empreinte SHA-256 du jeton, en hexadécimal minuscule : la clé de la ligne. */
    static String empreinte(String jeton) {
        return empreinte(jeton, "SHA-256");
    }

    static String empreinte(String jeton, String algorithme) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance(algorithme)
                    .digest(jeton.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException absent) {
            throw new IllegalStateException("Condensé " + algorithme + " indisponible.", absent);
        }
    }
}
