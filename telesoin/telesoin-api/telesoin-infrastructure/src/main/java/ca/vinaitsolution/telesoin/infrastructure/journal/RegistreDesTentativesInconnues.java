package ca.vinaitsolution.telesoin.infrastructure.journal;

import ca.vinaitsolution.telesoin.domain.identite.RegistreDesTentativesSurCompteInconnu;
import ca.vinaitsolution.telesoin.domain.identite.TentativeSurCompteInconnu;
import ca.vinaitsolution.telesoin.domain.partage.FenetreTemporelle;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.infrastructure.persistance.ClesDesTentativesRepository;
import ca.vinaitsolution.telesoin.infrastructure.persistance.TentativesSurCompteInconnuRepository;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Supplier;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

/**
 * Registre d'exploitation des tentatives sur un compte inconnu (devis 18.13, US-474, Liquibase 155; ADR-0229).
 *
 * <p>Aucun établissement n'est imputé : un identifiant qu'aucun compte ne porte n'appartient à personne. L'identifiant
 * saisi n'est jamais conservé : seule son empreinte HMAC-SHA256, sous une clé propre à la base tirée au premier usage,
 * l'est — elle rapproche les tentatives répétées sur un même identifiant sans permettre de le retrouver par une simple
 * liste de noms candidats.
 *
 * <p>Il se lit par période, page par page, les plus récentes d'abord (US-508, ADR-0130, Liquibase 174) : chaque
 * tentative avec le nombre de celles de la période qui portent la même empreinte, compté par la base.
 */
@Component
public class RegistreDesTentativesInconnues implements RegistreDesTentativesSurCompteInconnu {

    private final TentativesSurCompteInconnuRepository tentatives;
    private final ClesDesTentativesRepository cles;
    private final SecureRandom alea;
    private final Supplier<UUID> identifiants;

    @Autowired
    public RegistreDesTentativesInconnues(TentativesSurCompteInconnuRepository tentatives,
                                          ClesDesTentativesRepository cles) {
        this(tentatives, cles, new SecureRandom(), UUID::randomUUID);
    }

    RegistreDesTentativesInconnues(TentativesSurCompteInconnuRepository tentatives, ClesDesTentativesRepository cles,
                                   SecureRandom alea, Supplier<UUID> identifiants) {
        this.tentatives = tentatives;
        this.cles = cles;
        this.alea = alea;
        this.identifiants = identifiants;
    }

    /** Consigne la tentative; rend l'empreinte, seule trace de l'identifiant saisi. */
    public String consigner(String identifiantSaisi, String voie, Instant survenue) {
        String empreinte = empreinte(identifiantSaisi == null ? "" : identifiantSaisi.trim().toLowerCase(Locale.ROOT));
        tentatives.consigner(identifiants.get(), survenue, empreinte, voie);
        return empreinte;
    }

    @Override
    public Page<TentativeSurCompteInconnu> pendant(FenetreTemporelle periode, Pagination pagination) {
        Instant debut = periode.debut();
        // La base garde la microseconde : la dernière nanoseconde du jour, arrondie, tomberait au jour suivant.
        Instant fin = periode.fin().truncatedTo(ChronoUnit.MICROS);
        long total = tentatives.countBySurvenueABetween(debut, fin);
        List<TentativeSurCompteInconnu> page = tentatives.pendant(debut, fin,
                PageRequest.of(pagination.numeroPage(), pagination.taillePage()));
        return Page.de(page, pagination, total);
    }

    private String empreinte(String identifiant) {
        byte[] cle = HexFormat.of().parseHex(cle());
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(cle, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(identifiant.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException absente) {
            throw new IllegalStateException("HMAC-SHA256 absent de la JVM.", absente);
        }
    }

    /* Tirée une fois pour la base; deux instances qui la tirent ensemble gardent la première inscrite. */
    private String cle() {
        return cles.cle().orElseGet(() -> {
            byte[] tiree = new byte[32];
            alea.nextBytes(tiree);
            try {
                cles.tirerSiAbsente(HexFormat.of().formatHex(tiree));
            } catch (DataIntegrityViolationException devancee) {
                // Une autre instance l'a inscrite au même instant : la sienne fait foi.
            }
            return cles.cle().orElseThrow();
        });
    }
}
