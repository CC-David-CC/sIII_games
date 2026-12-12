package com.ksu.phonegames.game42;

import java.nio.file.Files;
import java.nio.file.Paths;

/** Stream real gameplay facts to the host SQL contract test. No planner or scripted events. */
public final class SimLog {
    public static void main(String[] args) throws Exception {
        byte[] bundle = Files.readAllBytes(Paths.get("app/src/main/assets/city.nn"));
        PolicyBank bank = PolicyBank.read(bundle);
        City city = new City(bank);
        for (int i = 0; i < 5400; i++) {
            city.step();
            if (i % 300 == 299) {
                for (Ledger.Change e : city.ledger.drain()) {
                    System.out.println(e.tick + "\t" + e.shift + "\t" + e.kind + "\t" + e.incident +
                        "\t" + e.actor + "\t" + e.subject + "\t" + e.detail);
                }
                if (i == 1199) city = City.restore(PolicyBank.read(bundle), city.save());
            }
        }
    }
}
