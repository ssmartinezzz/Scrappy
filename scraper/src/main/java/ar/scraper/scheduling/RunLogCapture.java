package ar.scraper.scheduling;

public interface RunLogCapture {

    Handle start(String loggerName);

    interface Handle {
        String lines();

        void close();
    }

    RunLogCapture NONE = name -> new Handle() {
        @Override public String lines() { return ""; }
        @Override public void close() { }
    };
}
