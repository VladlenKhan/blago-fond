package ru.mirea.fund.util;

import ru.mirea.fund.model.Donation;
import ru.mirea.fund.model.Donor;

import java.io.File;
import java.util.List;

public interface Exporter {

    String export(List<Donor> donors, List<Donation> donations, File target);

    String getDefaultFileName();

    String getFormatName();

    default String export(List<Donor> donors, List<Donation> donations) {
        return export(donors, donations, new File(getDefaultFileName()));
    }
}
