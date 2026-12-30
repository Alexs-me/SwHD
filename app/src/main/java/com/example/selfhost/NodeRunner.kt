package com.example.selfhost

/**
 * JNI entry into the embedded nodejs-mobile runtime.
 * Node may only be started once in a process; SelfHostService owns a dedicated
 * :selfhost process and terminates that process when Node exits.
 */
object NodeRunner {
    init {
        System.loadLibrary("statusdrop_node")
    }

    external fun startNode(arguments: Array<String>): Int
}
