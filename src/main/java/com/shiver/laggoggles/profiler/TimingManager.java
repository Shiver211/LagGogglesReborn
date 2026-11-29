package com.shiver.laggoggles.profiler;

/** The names and ordinal order are consumed by the legacy public result/packet format. */
public final class TimingManager {

    private TimingManager() {
    }

    public static final class EventTimings {

        public enum ThreadType {
            SERVER,
            CLIENT,
            ASYNC
        }

        public final String listener;
        public final Class<?> eventClass;
        public final ThreadType threadType;

        EventTimings(String listener, Class<?> eventClass, ThreadType threadType) {
            this.listener = listener;
            this.eventClass = eventClass;
            this.threadType = threadType;
        }

        @Override
        public boolean equals(Object obj) {
            if (!(obj instanceof EventTimings)) {
                return false;
            }
            EventTimings other = (EventTimings) obj;
            return eventClass == other.eventClass
                    && threadType == other.threadType
                    && listener.equals(other.listener);
        }

        @Override
        public int hashCode() {
            return (listener.hashCode() * 31 + eventClass.hashCode()) * 31 + threadType.ordinal();
        }
    }
}
